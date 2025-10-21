package com.github.cabutchei.wasagent;



import java.util.*;
import javax.management.*;
import com.ibm.websphere.management.*;
import com.ibm.websphere.management.exception.*;



class WasJmx {
    private AdminClient ac;
    private String serverState = "UNKNOWN";


    void connect(String host, int soapPort, String user, String pass, String sslProps, Properties extra) throws Exception {
        Properties p = new Properties();
        p.put(AdminClient.CONNECTOR_TYPE, AdminClient.CONNECTOR_TYPE_SOAP);
        p.put(AdminClient.CONNECTOR_HOST, host);
        p.put(AdminClient.CONNECTOR_PORT, String.valueOf(soapPort));
        if (user != null && !user.isEmpty()) p.put(AdminClient.USERNAME, user);
        if (pass != null && !pass.isEmpty()) p.put(AdminClient.PASSWORD, pass);
        if (sslProps != null && !sslProps.isEmpty()) p.put("com.ibm.SSL.ConfigURL", new java.io.File(sslProps).toURI().toURL().toString());
        if (extra != null) p.putAll(extra);
        this.ac = AdminClientFactory.createAdminClient(p);
}


    String getServerState(String cell, String node, String server) throws Exception {
        // Query the server MBean and read state attribute (simple + robust)
        ObjectName on = new ObjectName("WebSphere:type=Server,name="+server+",node="+node+",process="+server+",*" );
        Set<?> names = ac.queryNames(on, null);
        if (names.isEmpty()) return serverState = "DOWN";
        ObjectName srv = (ObjectName)names.iterator().next();
        Object val = ac.getAttribute(srv, "state"); // usually numeric; we'll map loosely
        String s = String.valueOf(val);
        if (s.contains("STARTED") || s.equals("1") || s.equalsIgnoreCase("STARTING")) {
            serverState = "UP";
        } else if (s.contains("STOPPED") || s.equals("0")) {
            serverState = "DOWN";
        } else {
            serverState = "UNKNOWN";
        }
            return serverState;
        }


    void stopServer(String cell, String node, String server, boolean force) throws Exception {
        // AdminControl stop server via MBean op
        ObjectName on = new ObjectName("WebSphere:type=Server,name="+server+",node="+node+",process="+server+",*");
        Set<?> names = ac.queryNames(on, null);
        if (names.isEmpty()) throw new RuntimeException("Server MBean not found");
        ObjectName srv = (ObjectName)names.iterator().next();
        String op = force ? "immediateShutdown" : "shutdown";
        ac.invoke(srv, op, new Object[] {}, new String[] {});
    }


    void startApp(String app) throws Exception { invokeAppMBean(app, "start" ); }
    void stopApp (String app) throws Exception { invokeAppMBean(app, "stop" ); }


    private void invokeAppMBean(String app, String op) throws Exception {
        ObjectName on = new ObjectName("WebSphere:type=Application,name="+app+",*");
        Set<?> names = ac.queryNames(on, null);
        if (names.isEmpty()) throw new RuntimeException("Application MBean not found: "+app);
        ObjectName appm = (ObjectName)names.iterator().next();
        ac.invoke(appm, op, new Object[] {}, new String[] {});
    }
}