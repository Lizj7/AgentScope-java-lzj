#!/bin/bash
#
#删除如下，添加新的规则，默认jvm为分配内存的一半，可支持在部署ENV自定义设置变量MEM_JVM_XMS，MEM_JVM_XMX
#JVM Memory Values
MEM_LIMIT=$(cat /sys/fs/cgroup/memory/memory.limit_in_bytes)
MEM=$[ $MEM_LIMIT/1024/1024 ]
if [ ! -z $MEM_JVM_XMS ] && [ ! -z $MEM_JVM_XMX ]; then
  MEM_JVM_XMS=${MEM_JVM_XMS}
  MEM_JVM_XMX=${MEM_JVM_XMX}
  export MEM_JVM_XMS MEM_JVM_XMX
else
  MEM_JVM_XMS=$[MEM/2]
  MEM_JVM_XMX=$[MEM/2]
  export MEM_JVM_XMS MEM_JVM_XMX
fi
#log function
appenv_init_log()
{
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
				echo "env $1:$2 is NOT empty!" && appenv_init_log "env $1:$2 is NOT empty!"
				break
			else
				echo "env $1:$2 is empty! check Again..." && appenv_init_log "env $1:$2 is empty! check Again..."
			fi
			sleep 1
			CountTime=$(expr $CountTime + 1)
			if [ $CountTime -ge 2 ]; then
				if [  -n "$2" ];then
					 echo "env $1:$2 is NOT empty!" && appenv_init_log "env $1:$2 is NOT empty!"
					break
				else
					echo "ERROR! env $1:$2 is empty!" && appenv_init_log "ERROR! env $1:$2 is empty!"
					exit 1
				fi
			fi
		done
	else
		echo "env $1:$2 is NOT empty!!!" && appenv_init_log "env $1:$2 is NOT empty!!!"
	fi
}
env_check_nofund_warning()
{
        if [ -z "$2" ];then
                echo "WARNING! env $1:$2 is empty!" && appenv_init_log "WARNING! env $1:$2 is empty!"
        else
                echo "env $1:$2 is NOT empty!!!" && appenv_init_log "env $1:$2 is NOT empty!!!"
        fi
}
######################-main-#######################
#log dir init
[ ! -d "/applogs/appenvinitlog" ] && mkdir -p /applogs/appenvinitlog
APPENV_INIT_LOG=/applogs/appenvinitlog/appenv_init.log."$HOSTNAME"."$(date +%F)"
#must exist ENV Value!!!
ENV_LIST_MUST="HOSTNAME MEM_JVM_XMS MEM_JVM_XMX"
for ENV in $ENV_LIST_MUST;
do
	eval ENV_NAME="$ENV"
	eval ENV_VALUE="\$$ENV"
	env_check_nofund_exit "$ENV_NAME" "$ENV_VALUE"
done
#not must exist ENV Value!!!
ENV_LIST_NOTMUST="CFG_SERVER_URL APP_ENV UTS_COLLECTOR_URL SERVICE_GROUP CLUSTER_NAME"
for ENV in $ENV_LIST_NOTMUST;
do
	eval ENV_NAME="$ENV"
        eval ENV_VALUE="\$$ENV"
        env_check_nofund_warning "$ENV_NAME" "$ENV_VALUE"
done
#applog Dir init
mkdir -p /applogs/$HOSTNAME && rm -rf /home/app/logs && ln -s /applogs/$HOSTNAME /home/app/logs
if [ -d "/home/app/logs" ];then
	echo "DIR "/home/app/logs" "/applogs/$HOSTNAME" exist!" && appenv_init_log "DIR "/home/app/logs" "/applogs/$HOSTNAME" exist!"
else
	echo "DIR "/home/app/logs" "/applogs/$HOSTNAME" NOT exist!" && appenv_init_log "DIR "/home/app/logs" "/applogs/$HOSTNAME" NOT exist!"
	exit 1
fi
# 上述脚本禁止更改
##############################################################################
# 可在此添加自定义逻辑
# 可在此添加自定义逻辑
##############################################################################
# 下述脚本禁止更改
#run java
exec $(eval echo "$@")