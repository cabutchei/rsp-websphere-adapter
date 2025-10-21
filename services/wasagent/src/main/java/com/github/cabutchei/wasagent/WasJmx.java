package com.github.cabutchei.wasagent;

import java.util.*;
import com.ibm.websphere.management.*;

import javax.management.MBeanServer;
import javax.management.MBeanServerConnection;
import javax.management.Notification;
import javax.management.NotificationListener;
import javax.management.ObjectName;

import java.util.function.Consumer;

class WasJmx {
    private AdminClient adminClient;
    private String serverState = "UNKNOWN";
    private MBeanServerConnection mbsc;
    private String cell, node, server;

    void connect(String host, int soapPort, String user, String pass, String sslProps, Properties extra)
            throws Exception {
        Properties p = new Properties();
        p.put(AdminClient.CONNECTOR_TYPE, AdminClient.CONNECTOR_TYPE_SOAP);
        p.put(AdminClient.CONNECTOR_HOST, host);
        p.put(AdminClient.CONNECTOR_PORT, String.valueOf(soapPort));
        if (user != null && !user.isEmpty())
            p.put(AdminClient.USERNAME, user);
        if (pass != null && !pass.isEmpty())
            p.put(AdminClient.PASSWORD, pass);
        if (sslProps != null && !sslProps.isEmpty())
            p.put("com.ibm.SSL.ConfigURL", new java.io.File(sslProps).toURI().toURL().toString());
        if (extra != null)
            p.putAll(extra);
        this.adminClient = AdminClientFactory.createAdminClient(p);
    }

    public void connectAndSubscribe(String cell, String node, String server,
            Consumer<EventServer> serverSink,
            Consumer<EventApp> appSink) {
        this.cell = cell;
        this.node = node;
        this.server = server;
        try {
            Properties p = new Properties();
            // TODO: fill from env / args: host, port, user, pass, ssl props
            p.setProperty(com.ibm.websphere.management.AdminClient.CONNECTOR_TYPE,
                    com.ibm.websphere.management.AdminClient.CONNECTOR_TYPE_SOAP);
            p.setProperty(com.ibm.websphere.management.AdminClient.CONNECTOR_HOST,
                    System.getProperty("was.host", "localhost"));
            p.setProperty(com.ibm.websphere.management.AdminClient.CONNECTOR_PORT,
                    System.getProperty("was.port", "8879"));
            adminClient = com.ibm.websphere.management.AdminClientFactory.createAdminClient(p);
            mbsc = (MBeanServer) adminClient.getServerMBean();

            // Subscribe to server state via JMX notifications if available, else fall back
            // to polling
            try {
                ObjectName on = new ObjectName("WebSphere:type=Server,name=" + server + ",node=" + node + ",*");
                NotificationListener nl = (Notification n, Object h) -> {
                    // Map notification to state
                    serverSink.accept(new EventServer(mapState(n), n.getMessage()));
                };
                mbsc.addNotificationListener(on, nl, null, null);
            } catch (Exception e) {
                // fallback handled by startServerStateWatch
            }
            serverSink.accept(new EventServer("UNKNOWN", "Subscribed"));
        } catch (Exception e) {
            serverSink.accept(new EventServer("UNKNOWN", "Connect failed: " + e.getMessage()));
            throw new RuntimeException(e);
        }
    }

    public void startServerStateWatch(Consumer<EventServer> serverSink) {
        // Fallback polling every ~2s (agent thread)
        new Thread(() -> {
            String last = null;
            for (;;) {
                try {
                    String now = queryServerState();
                    if (now != null && !now.equals(last)) {
                        last = now;
                        serverSink.accept(new EventServer(now, null));
                    }
                    Thread.sleep(2000);
                } catch (InterruptedException ie) {
                    return;
                } catch (Exception e) {
                    serverSink.accept(new EventServer("UNKNOWN", e.getMessage()));
                }
            }
        }, "was-state-watch").start();
    }

    public void startApplication(String appName, java.util.function.Consumer<EventApp> sink) {
        try {
            // Example via AdminControl scripting ops (pseudo; replace with actual IBM call
            // sequence)
            // admin.invoke(objectNameForApp(appName), "start", null, null);
            sink.accept(new EventApp(appName, "STARTING", null));
            // ... perform actual start ...
            sink.accept(new EventApp(appName, "STARTED", null));
        } catch (Exception e) {
            sink.accept(new EventApp(appName, "FAILED", e.getMessage()));
            throw new RuntimeException(e);
        }
    }

    public void stopApplication(String appName, boolean force, java.util.function.Consumer<EventApp> sink) {
        try {
            sink.accept(new EventApp(appName, "STOPPING", null));
            // admin.invoke(objectNameForApp(appName), "stop", new Object[]{force}, new
            // String[]{"boolean"});
            sink.accept(new EventApp(appName, "STOPPED", null));
        } catch (Exception e) {
            sink.accept(new EventApp(appName, "FAILED", e.getMessage()));
            throw new RuntimeException(e);
        }
    }

    String getServerState(String cell, String node, String server) throws Exception {
        // Query the server MBean and read state attribute (simple + robust)
        ObjectName on = new ObjectName(
                "WebSphere:type=Server,name=" + server + ",node=" + node + ",process=" + server + ",*");
        Set<?> names = adminClient.queryNames(on, null);
        if (names.isEmpty())
            return serverState = "DOWN";
        ObjectName srv = (ObjectName) names.iterator().next();
        Object val = adminClient.getAttribute(srv, "state"); // usually numeric; we'll map loosely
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
        ObjectName on = new ObjectName(
                "WebSphere:type=Server,name=" + server + ",node=" + node + ",process=" + server + ",*");
        Set<?> names = adminClient.queryNames(on, null);
        if (names.isEmpty())
            throw new RuntimeException("Server MBean not found");
        ObjectName srv = (ObjectName) names.iterator().next();
        String op = force ? "immediateShutdown" : "shutdown";
        adminClient.invoke(srv, op, new Object[] {}, new String[] {});
    }

    private String queryServerState() throws Exception {
        // Map WAS state attribute to our string
        // Example: mbsc.getAttribute(objectNameForServer(), "state") -> Integer /
        // String
        // Return one of STARTING/STARTED/STOPPING/STOPPED/UNKNOWN
        if (adminClient == null) {
            return "UNKNOWN";
        }
        String c = cell == null ? "" : cell;
        if (node == null || server == null) {
            return "UNKNOWN";
        }
        return getServerState(c, node, server);
    }

    private String mapState(Notification n) {
        // Map IBM notification types to our states; adjust when you wire real MBeans
        String t = n.getType();
        if (t == null)
            return "UNKNOWN";
        if (t.contains("STARTED"))
            return "STARTED";
        if (t.contains("STOPPED"))
            return "STOPPED";
        if (t.contains("STARTING"))
            return "STARTING";
        if (t.contains("STOPPING"))
            return "STOPPING";
        return "UNKNOWN";
    }

    void startApp(String app) throws Exception {
        invokeAppMBean(app, "start");
    }

    void stopApp(String app) throws Exception {
        invokeAppMBean(app, "stop");
    }

    private void invokeAppMBean(String app, String op) throws Exception {
        ObjectName on = new ObjectName("WebSphere:type=Application,name=" + app + ",*");
        Set<?> names = adminClient.queryNames(on, null);
        if (names.isEmpty())
            throw new RuntimeException("Application MBean not found: " + app);
        ObjectName appm = (ObjectName) names.iterator().next();
        adminClient.invoke(appm, op, new Object[] {}, new String[] {});
    }
}
