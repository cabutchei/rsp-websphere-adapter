package com.github.cabutchei.rsp.websphere;




public class Util {
    public static final String TYPE_ID = "com.github.cabutchei.rsp.websphere.base";
    public static final String TYPE_NAME = "WebSphere Traditional (Windows)"; // Attribute keys exposed to the RSP UI
    public static final String TYPE_DESC = "Windows-only WebSphere Base adapter (RSP 0.26.7).";
    public static final String ATTR_WAS_HOME = "was.home"; // C:\IBM\\WebSphere\\AppServer
    public static final String ATTR_PROFILE = "was.profile"; // AppSrv01
    public static final String ATTR_SERVER = "was.server"; // server1
    public static final String ATTR_USERNAME = "was.username"; // optional
    public static final String ATTR_PASSWORD = "was.password"; // optional
    public static final String ATTR_APP_NAME = "app.name"; // optional for publish
    public static final String ATTR_APP_EAR = "app.ear"; // optional for publish
    public static final String ATTR_TIMEOUT_SEC = "timeout.sec"; // default 300

    public static String winJoin(String... parts) {
        if (parts == null || parts.length == 0) return "";
            StringBuilder sb = new StringBuilder();
        for (int i=0;i<parts.length;i++) {
            if (i>0) sb.append('\\');
            sb.append(parts[i]);
        }
        return sb.toString();
    }
}
