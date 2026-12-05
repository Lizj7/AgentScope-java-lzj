##基础镜像
FROM harboregistry.hzbtest:8443/base/hzbank-kylin10-arm-jdk17:20260521
#标签
LABEL "author"="lizhijian1@hzbank.com"
LABEL "subsystem"="SUBSYS_RISK_AGAS"
#默认工作目录
WORKDIR /home/app
ENV LANG="zh_CN.utf8"
ENV LC_ALL="zh_CN.utf8"
#构建所需参数
ARG APP_FILE="risk-agas.jar"
ARG APP_LOCATION="/home/app/apps"
ARG APP_PORT="8000"
#复制所需文件
COPY "${APP_FILE}" "${APP_LOCATION}"/
COPY startup.sh /home/app/shbin/
# 去除startup.sh每行结尾的(\r)字符,确保该文件在Linux系统上能够正确地执行
RUN sed -i 's/\r$//' /home/app/shbin/startup.sh
COPY hzb-otel-javaagent.jar /home/app/trace-otel/boot/
COPY trace-otel.properties /home/app/trace-otel/config/
COPY bootstrap.yml /home/app/apps/config/
# 修改目录权限
RUN chown -R app:app /home/app && chmod 755 -R /home/app
#默认运行用户
USER app
#添加系统环境变量
ENV APP_FILE="risk-agas.jar" \
APP_LOCATION="/home/app/apps" \
APP_PORT="8000"

#从你的资源单了解到，你使用了行里的配置中心；但是如果没有使用行里的配置中心，你需要将此行注释掉（在下面一行开头添加一个字符'#'即可）
# ENV CONFIG_LOCATION="-Dspring.config.location=/home/app/apps/config/bootstrap.yml"

ENV TRACE_JAVAAGENT_OPTS="-javaagent:/home/app/trace-otel/boot/hzb-otel-javaagent.jar -Dotel.javaagent.configuration-file=/home/app/trace-otel/config/trace-otel.properties"
ENV JAVA_OPTS="-Xlog:gc*,safepoint:file=/home/app/logs/gc_log.log:time,uptime,level,tags:filecount=10,filesize=30M \
-XX:ReservedCodeCacheSize=512m -XX:MetaspaceSize=512m -XX:+HeapDumpOnOutOfMemoryError \
-XX:HeapDumpPath=/home/app/logs/java_pid.hprof -XX:ErrorFile=/home/app/logs/error_file.txt \
${TRACE_JAVAAGENT_OPTS} -Dserver.port=${APP_PORT} ${CONFIG_LOCATION}"
#兼容软链接式日志映射启动
ENTRYPOINT ["/usr/bin/tini","--","/home/app/shbin/startup.sh"]
CMD ["java","-Xms${MEM_JVM_XMS}m -Xmx${MEM_JVM_XMX}m", "${JAVA_OPTS}", "-jar", "${APP_LOCATION}/${APP_FILE}"]
