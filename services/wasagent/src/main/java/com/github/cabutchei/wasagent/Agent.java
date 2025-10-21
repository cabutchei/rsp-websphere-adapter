package com.github.cabutchei.wasagent;



import java.util.*;


class Agent {
    private final RpcIO io; private final WasJmx jmx = new WasJmx();


    Agent(RpcIO io){ this.io = io; }


    void loop() throws Exception {
        for(;;) {
            Map<String,Object> req = io.readJson(); if (req == null) return; // EOF
            String id = (String) req.get("id");
            String method = (String) req.get("method");
            Map<String,Object> p = (Map<String,Object>) req.get("params"); if (p==null) p = new HashMap<>();
            try {
                Object result;
                switch(method) {
                    case "connect": result = handleConnect(p); break;
                    case "state.get": result = handleStateGet(p); break;
                    case "server.stop": result = handleServerStop(p); break;
                    case "app.start": result = handleAppStart(p); break;
                    case "app.stop": result = handleAppStop(p); break;
                    default: throw new IllegalArgumentException("Unknown method: "+method);
                }
                io.writeJson(RpcUtil.ok(id, result));
            } catch (Throwable t) {
                io.writeJson(RpcUtil.err(id, 1, t.toString()));
            }
        }
    }


    private Object handleConnect(Map<String,Object> p) throws Exception {
        String host = (String)p.getOrDefault("host","localhost");
        int soap = Integer.parseInt(String.valueOf(p.getOrDefault("soapPort", 8880)));
        String user=(String)p.get("user"); String pass=(String)p.get("password");
        String ssl =(String)p.get("sslClientProps");
        jmx.connect(host, soap, user, pass, ssl, new Properties());
        return Map.of("ok", true);
    }

    private Object handleStateGet(Map<String,Object> p) throws Exception {
        String cell =(String)p.getOrDefault("cell", "");
        String node =(String)p.get("node");
        String srv =(String)p.get("server");
        String s = jmx.getServerState(cell, node, srv);
        return Map.of("state", s);
    }
    private Object handleServerStop(Map<String,Object> p) throws Exception {
        String cell =(String)p.getOrDefault("cell", "");
        String node =(String)p.get("node");
        String srv =(String)p.get("server");
        boolean force = Boolean.parseBoolean(String.valueOf(p.getOrDefault("force", Boolean.TRUE)));
        jmx.stopServer(cell, node, srv, force);
        return Map.of("ok", true);
    }
    private Object handleAppStart(Map<String,Object> p) throws Exception {
        String app=(String)p.get("name");
        jmx.startApp(app);
        return Map.of("ok",true);
    }

    private Object handleAppStop (Map<String,Object> p) throws Exception {
        String app=(String)p.get("name");
        jmx.stopApp (app);
        return Map.of("ok",true); }
    }