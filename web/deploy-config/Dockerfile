# 基础镜像
FROM prdharboregistry.hzbtest:8443/base/hzbank-kylin10-nginx1.22.1:20260629
# 标签
LABEL "author"="lizhijian1@hzbank.com"
LABEL "subsystem"="SUBSYS_RISK_AGWB"
# 构建时用户
USER root
# 默认工作目录
WORKDIR /home/nginx
ENV LANG="zh_CN.utf8"
ENV LC_ALL="zh_CN.utf8"
# 构建所需参数
ARG SUBSYS_PROJECT="riskAgentWeb"
# 复制所需文件
COPY ./dist  /home/nginx/nginx/html/$SUBSYS_PROJECT
COPY startup.sh /home/nginx/nginx/sbin/startup.sh
# 去除startup.sh每行结尾的(\r)字符,确保该文件在Linux系统上能够正确地执行
RUN sed -i 's/\r$//' /home/nginx/nginx/sbin/startup.sh
# 修改目录权限
RUN chown -R nginx:nginx /home/nginx && chmod 755 -R /home/nginx
# 创建 /applogs 目录
RUN mkdir /applogs && chown nginx:nginx /applogs
# 默认运行用户
USER nginx
# 添加系统环境变量
#...

ENTRYPOINT ["/usr/bin/tini", "--", "/home/nginx/nginx/sbin/startup.sh"]
CMD ["nginx", "-g", "daemon off;"]
