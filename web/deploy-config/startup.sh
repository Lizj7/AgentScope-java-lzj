#!/bin/bash
#log function
appenv_init_log()
{
    echo "$1"
    echo "($(date +"%Y-%m-%d %H:%M:%S")) | $1" >> $APPENV_INIT_LOG
}
#env check function
env_check_nofund_exit()
{
    CountTime=0
    if [ -z "$2" ];then
        while true
        do
            if [ -n "$2"  ];then
                appenv_init_log "env $1:$2 is NOT empty!"
                break
            else
                appenv_init_log "env $1:$2 is empty! check Again..."
            fi
            sleep 1
            CountTime=$(expr $CountTime + 1)
            if [ $CountTime -ge 2 ]; then
                if [  -n "$2" ];then
                    appenv_init_log "env $1:$2 is NOT empty!"
                    break
                else
                    appenv_init_log "ERROR! env $1:$2 is empty!"
                    exit 1
                fi
            fi
        done
    else
        appenv_init_log "env $1:$2 is NOT empty!!!"
    fi
}
env_check_nofund_warning()
{
    if [ -z "$2" ];then
        appenv_init_log "WARNING! env $1:$2 is empty!"
    else
        appenv_init_log "env $1:$2 is NOT empty!!!"
    fi
}
# 日志打包
nginx_log_rotate()
{
    local BEGIN=2330
    local END=2359
    local INTERVAL=59
    local NGINX_PID_FILE=/home/nginx/nginx/run/nginx.pid
    local LOG_DIR=/home/nginx/nginx/logs
    cd "$LOG_DIR" || \
        { appenv_init_log "[LOG_ROTATE] 日志打包守护进程启动失败：$LOG_DIR 目录不存在"; return 1; }
    appenv_init_log "[LOG_ROTATE] 启动日志打包守护进程。目标日志：$LOG_DIR/*.log，例行时间：$BEGIN-$END"
    while true; do
        sleep $INTERVAL
        local NOW=$(date +%H%M)
        local TODAY=$(date +%Y%m%d)
        if [ "$NOW" -ge "$BEGIN" ] && [ "$NOW" -le "$END" ] && [ ! -d "$TODAY" ]; then
            appenv_init_log "[LOG_ROTATE] $TODAY $NOW 开始本次日志打包，目录 $LOG_DIR/$TODAY"
            mkdir -p "$TODAY"
            # 重名命日志文件，例如 access.log -> access.20260214.log
            # 日志文件改名并不中断 nginx 的日志保存（fd 没变）
            shopt -s nullglob; local LOG_FILES=(*.log); shopt -u nullglob
            local LOG_LIST=()
            for log_file in "${LOG_FILES[@]}"; do
                [ -f "$log_file" ] || continue
                mv "$log_file" "${log_file}.${TODAY}"
                LOG_LIST+=("${log_file}.${TODAY}")
            done
            # 告知 nginx 创建新的日志文件，例如 access.log
            # 并开始向新的日志文件保存日志
            if [ -f "$NGINX_PID_FILE" ]; then
                kill -USR1 $(cat "$NGINX_PID_FILE")
            else
                appenv_init_log "[LOG_ROTATE] $NGINX_PID_FILE 文件不存在，放弃本次日志打包"; rm -rf "$TODAY"; continue
            fi
            # 最后处理耗时的日志压缩，例如 20260214/access.20260214.tar.gz
            for f in "${LOG_LIST[@]}"; do
                (tar -zcf "$TODAY/${f}.tar.gz" "$f" && rm -f "$f" )&
            done
	    # 等待上述压缩进程结束
            wait
            NOW=$(date +%H%M)
            TODAY=$(date +%Y%m%d)
            appenv_init_log "[LOG_ROTATE] 本次日志打包任务于 $TODAY $NOW 结束"
        fi
    done
}
# 挂载的 nginx.conf 通常只读，无法修改
# 该函数提醒：不允许在 nginx.conf 里出现的配置指令
check_nginx_conf() {
    local NGINX_CONF_FILE=/home/nginx/nginx/conf/nginx.conf
    # 这些指令通常与 nginx 本身运行相关
    #
    # worker_processes 配置的值由 deployment 环境变量注入，经此脚本在 -g 中设置
    # 挂载的 nginx.conf 出现此指令会导致 nginx 出现重复配置指令错误
    #
    # pid 和 file_lock 配置与非 root 用户启动相关，不允许修改
    local forbidden_directives=("worker_processes" "pid" "file_lock")
    for directive in "${forbidden_directives[@]}"; do
        if grep -vE '^\s*#' "$NGINX_CONF_FILE" | grep -qE "^\s*$directive\s+"; then
            appenv_init_log "[NGINX_CONF_CHECK] $directive 由基础设施配置，重复配置将导致 Nginx 无法启动，请从挂载的 nginx.conf 中移除"
            exit 1
        fi
        appenv_init_log "[NGINX_CONF_CHECK] $directive [OK]"
    done
}
######################-main-#######################
#log dir init
[ ! -d "/applogs/appenvinitlog" ] && mkdir -p /applogs/appenvinitlog
APPENV_INIT_LOG=/applogs/appenvinitlog/appenv_init.log."$HOSTNAME"."$(date +%F)"
#must exist ENV Value!!!
ENV_LIST_MUST="HOSTNAME"
for ENV in $ENV_LIST_MUST;
do
    eval ENV_NAME="$ENV"
    eval ENV_VALUE="\$$ENV"
    env_check_nofund_exit "$ENV_NAME" "$ENV_VALUE"
done
#not must exist ENV Value!!!
#ENV_LIST_NOTMUST="CFG_SERVER_URL APP_ENV UTS_COLLECTOR_URL SERVICE_GROUP CLUSTER_NAME"
ENV_LIST_NOTMUST=""
for ENV in $ENV_LIST_NOTMUST;
do
    eval ENV_NAME="$ENV"
    eval ENV_VALUE="\$$ENV"
    env_check_nofund_warning "$ENV_NAME" "$ENV_VALUE"
done
#applog Dir init
NGINX_LOG=/home/nginx/nginx/logs
mkdir -p /applogs/$HOSTNAME && rm -rf "$NGINX_LOG" && ln -s /applogs/$HOSTNAME "$NGINX_LOG"
if [ -d "$NGINX_LOG" ];then
    appenv_init_log "DIR "$NGINX_LOG" "/applogs/$HOSTNAME" exist!"
else
    appenv_init_log "DIR "$NGINX_LOG" "/applogs/$HOSTNAME" NOT exist!"
    exit 1
fi
if [ "$1" = "nginx" ]; then
    # 日志打包
    (
        export -f appenv_init_log
        export -f nginx_log_rotate
        export APPENV_INIT_LOG
        setsid --fork bash -c "nginx_log_rotate"
    )
    check_nginx_conf
    # 根据 Deployment.yaml 中的 limits.cpu 配置，动态设置 worker_processes
    # 1、Deployment.yaml 配置 NGINX_WORKER_NUM 环境变量注入
    # 2、环境变量值由 K8S 计算，最小为 1
    # 3、worker_processes 由 nginx -g 选项设定，
    #       所以不允许 nginx.conf 中出现重复的配置
    #
    # 重复的 -g 会产生覆盖，利用该特性覆盖原来 CMD 中的 -g 设置。
    set -- "$@" -g "daemon off; worker_processes $NGINX_WORKER_NUM;"
    appenv_init_log "以命令 $*，启动 Nginx"
fi
# 上述脚本禁止更改
##############################################################################
# 可在此添加自定义逻辑
# 可在此添加自定义逻辑
##############################################################################
# 下述脚本禁止更改
exec "$@"