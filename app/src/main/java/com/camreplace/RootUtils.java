package com.camreplace;

import java.io.File;

public class RootUtils {

    public static boolean isRooted() {
        String[] paths = {
            "/system/bin/su", "/system/xbin/su", "/sbin/su",
            "/su/bin/su", "/magisk/.core/bin/su"
        };
        for (String path : paths) {
            if (new File(path).exists()) return true;
        }
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            byte[] out = p.getInputStream().readAllBytes();
            String result = new String(out);
            return result.contains("uid=0");
        } catch (Exception e) {
            return false;
        }
    }

    public static void runAsRoot(String cmd) throws Exception {
        Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
        p.waitFor();
    }
}
