package com.ylnpf.ezmodopt.memory;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

public final class JvmGcAdvisor {

    private JvmGcAdvisor() {}

    public static String getGcRuntimeSummary() {
        List<GarbageCollectorMXBean> beans = ManagementFactory.getGarbageCollectorMXBeans();
        long totalCount = 0L;
        long totalTimeMs = 0L;
        StringBuilder names = new StringBuilder();
        for (GarbageCollectorMXBean b : beans) {
            long c = b.getCollectionCount();
            long t = b.getCollectionTime();
            if (c > 0) totalCount += c;
            if (t > 0) totalTimeMs += t;
            if (names.length() > 0) names.append(", ");
            names.append(b.getName());
        }
        return String.format("Java %s | GC: [%s] | \u7d2f\u8ba1 %d \u6b21 / %d ms",
            System.getProperty("java.version", "?"),
            names.toString(),
            totalCount,
            totalTimeMs
        );
    }

    public static List<String> diagnoseJvmArgs() {
        List<String> findings = new ArrayList<>();
        List<String> args = ManagementFactory.getRuntimeMXBean().getInputArguments();
        boolean useG1 = false;
        boolean useZgc = false;
        boolean hasXmn = false;
        boolean disableAdaptive = false;

        for (String a : args) {
            if ("-XX:+UseG1GC".equals(a)) useG1 = true;
            if ("-XX:+UseZGC".equals(a)) useZgc = true;
            if (a.startsWith("-Xmn")) hasXmn = true;
            if ("-XX:-UseAdaptiveSizePolicy".equals(a)) disableAdaptive = true;
        }

        int major = parseJavaMajor();
        if (useG1 && hasXmn) {
            findings.add("\u68c0\u6d4b\u5230 G1GC \u4e0b\u8bbe\u7f6e\u4e86 -Xmn\uff0c\u4f1a\u7834\u574f G1 \u52a8\u6001\u65b0\u751f\u4ee3\u8c03\u4f18\u5e76\u52a0\u5267\u5361\u987f\uff0c\u5efa\u8bae\u79fb\u9664 -Xmn\u3002");
        }
        if (useG1 && disableAdaptive) {
            findings.add("\u68c0\u6d4b\u5230 -XX:-UseAdaptiveSizePolicy\uff0c\u5efa\u8bae\u79fb\u9664\u8be5\u53c2\u6570\u4ee5\u964d\u4f4e GC \u505c\u987f\u3002");
        }
        if (major >= 21 && !useZgc) {
            findings.add("\u5f53\u524d\u4e3a Java " + major + "\uff0c\u63a8\u8350\u5c1d\u8bd5\u5206\u4ee3 ZGC (-XX:+UseZGC -XX:+ZGenerational)\uff0c\u53ef\u5c06 GC \u505c\u987f\u964d\u81f3 1ms \u4ee5\u5185\u3002");
        }
        if (findings.isEmpty()) {
            findings.add("JVM GC \u53c2\u6570\u5065\u5eb7\uff0c\u672a\u53d1\u73b0\u5e38\u89c1\u53cd\u6a21\u5f0f\u3002");
        }
        return findings;
    }

    private static int parseJavaMajor() {
        String ver = System.getProperty("java.version", "8");
        try {
            if (ver.startsWith("1.")) {
                return Integer.parseInt(ver.substring(2, 3));
            }
            int dot = ver.indexOf('.');
            int dash = ver.indexOf('-');
            int end = ver.length();
            if (dot > 0) end = Math.min(end, dot);
            if (dash > 0) end = Math.min(end, dash);
            return Integer.parseInt(ver.substring(0, end));
        } catch (Throwable ignored) {
            return 8;
        }
    }
}
