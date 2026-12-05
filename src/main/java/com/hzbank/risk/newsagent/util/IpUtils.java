package com.hzbank.risk.newsagent.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import lombok.extern.slf4j.Slf4j;

import java.net.*;
import java.util.Enumeration;
import java.util.List;

/**
 * @author kf458
 */
@Slf4j
@SuppressWarnings("unused")
public class IpUtils {

    private IpUtils() {
    }

    private static final String LOCAL_HOST = "127.0.0.1";

    private static final boolean IS_WINDOWS = System.getProperty("os.name").contains("Windows");

    private static List<String> localIps = CollUtil.newArrayList();

    private static final class LocalIpHolder {

        private static final String LOCAL_IP = getIp();

    }

    /**
     * 获取服务器任意一个ip
     *
     * @return 返回
     */
    public static String getHostAddress() {
        return LocalIpHolder.LOCAL_IP;
    }

    /**
     * 获取服务器所有ip
     *
     * @return 返回
     */
    public static List<String> getHostAddresses() {
        if (CollUtil.isEmpty(localIps)) {
            synchronized (IpUtils.class) {
                if (CollUtil.isEmpty(localIps)) {
                    localIps = getIps();
                }
            }
        }
        return localIps;
    }

    /**
     * 获取服务器任意一个ip
     *
     * @return 返回
     */
    private static String getIp() {
        try {
            if (IS_WINDOWS) {
                return Inet4Address.getLocalHost().getHostAddress();
            }
            Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
            NetworkInterface networkInterface;
            Enumeration<InetAddress> inetAddresses;
            InetAddress inetAddress;
            String hostAddress;
            while (networkInterfaces.hasMoreElements()) {
                networkInterface = networkInterfaces.nextElement();
                String name = networkInterface.getName();
                if (!name.contains("docker") && !name.contains("lo")) {
                    inetAddresses = networkInterface.getInetAddresses();
                    while (inetAddresses.hasMoreElements()) {
                        inetAddress = inetAddresses.nextElement();
                        if (!inetAddress.isLoopbackAddress()) {
                            hostAddress = inetAddress.getHostAddress();
                            if (!hostAddress.contains("fe80") && !hostAddress.contains("0:0:")
                                    && !hostAddress.contains("::")) {
                                log.info("服务器IP:{}", hostAddress);
                                return hostAddress;
                            }
                        }
                    }
                }
            }
        } catch (UnknownHostException | SocketException e) {
            log.error("获取服务器IP报错！", e);
        }
        return LOCAL_HOST;
    }

    /**
     * 获取服务器所有ip
     *
     * @return 返回
     */
    private static List<String> getIps() {
        List<String> ips = CollUtil.newArrayList();
        try {
            if (IS_WINDOWS) {
                ips.add(Inet4Address.getLocalHost().getHostAddress());
            } else {
                Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
                NetworkInterface networkInterface;
                Enumeration<InetAddress> inetAddresses;
                InetAddress inetAddress;
                String hostAddress;
                while (networkInterfaces.hasMoreElements()) {
                    networkInterface = networkInterfaces.nextElement();
                    String name = networkInterface.getName();
                    if (!name.contains("docker") && !name.contains("lo")) {
                        inetAddresses = networkInterface.getInetAddresses();
                        while (inetAddresses.hasMoreElements()) {
                            inetAddress = inetAddresses.nextElement();
                            if (!inetAddress.isLoopbackAddress()) {
                                hostAddress = inetAddress.getHostAddress();
                                if (!hostAddress.contains("fe80") && !hostAddress.contains("0:0:")
                                        && !hostAddress.contains("::")) {
                                    ips.add(hostAddress);
                                }
                            }
                        }
                    }
                }
            }
        } catch (UnknownHostException | SocketException e) {
            log.error("获取服务器IP报错！", e);
        }
        log.info("服务器所有IP:{}", JSON.toJSONString(ips));
        return ips;
    }

    public static Boolean isSameIp(String ip) {
        if (StrUtil.isBlank(LocalIpHolder.LOCAL_IP)) {
            return StrUtil.equals(ip, getHostAddress());
        } else {
            return StrUtil.equals(ip, LocalIpHolder.LOCAL_IP);
        }
    }

}
