package com.github.cabutchei.rsp.websphere;




import java.io.*;
import java.nio.charset.Charset;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import com.fasterxml.jackson.databind.*;




class AgentClient {
    private final File agentJar;
    private Process proc;
    private BufferedReader in;
    private PrintWriter out;
    private final Map<String, CompletableFuture<Map<String, Object>>> inflight = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();

    AgentClient(File agentJar) {
        this.agentJar = agentJar;
    }

    synchronized void start() throws IOException {
        if (proc != null && proc.isAlive())
            return;
        ProcessBuilder pb = new ProcessBuilder("java", "-jar", agentJar.getAbsolutePath());
        pb.redirectErrorStream(true);
        proc = pb.start();
        in = new BufferedReader(new InputStreamReader(proc.getInputStream(), Charset.defaultCharset()));
        out = new PrintWriter(new OutputStreamWriter(proc.getOutputStream(), Charset.defaultCharset()), true);
        // Reader thread
        Thread t = new Thread(this::readerLoop, "was-agent-reader");
        t.setDaemon(true);
        t.start();
    }

    private void readerLoop() {
        String line;
        try {
            while ((line = in.readLine()) != null) {
                Map<String, Object> msg = parse(line);
                Object id = msg.get("id");
                if (id != null) {
                    CompletableFuture<Map<String, Object>> f = inflight.remove(String.valueOf(id));
                    if (f != null)
                        f.complete(msg);
                } else {
                    // event – you can route to delegate here if desired
                }
            }
        } catch (IOException ignored) {
        }
    }

    private static Map<String, Object> parse(String s) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readValue(s, Map.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String json(Map<String, Object> m) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(m);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private CompletableFuture<Map<String, Object>> call(String method, Map<String, Object> params) {
        String id = Long.toString(ids.incrementAndGet());
        Map<String, Object> req = new HashMap<>();
        req.put("id", id);
        req.put("method", method);
        req.put("params", params == null ? Collections.emptyMap() : params);
        CompletableFuture<Map<String, Object>> f = new CompletableFuture<>();
        inflight.put(id, f);
        out.println(json(req));
        return f;
    }

    CompletableFuture<Void> connect(String host, int soapPort, String user, String pass, String sslProps) {
        Map<String, Object> p = new HashMap<>();
        p.put("host", host);
        p.put("soapPort", soapPort);
        if (user != null)
            p.put("user", user);
        if (pass != null)
            p.put("password", pass);
        if (sslProps != null)
            p.put("sslClientProps", sslProps);
        return call("connect", p).thenApply(m -> null);
    }

    CompletableFuture<String> stateGet(String cell, String node, String server) {
        Map<String, Object> p = new HashMap<>();
        if (cell != null)
            p.put("cell", cell);
        p.put("node", node);
        p.put("server", server);
        return call("state.get", p).thenApply(m -> {
            Map<String, Object> res = (Map<String, Object>) m.get("result");
            return String.valueOf(res.get("state"));
        });
    }

    CompletableFuture<Void> serverStop(String cell, String node, String server, boolean force) {
        Map<String, Object> p = new HashMap<>();
        if (cell != null)
            p.put("cell", cell);
        p.put("node", node);
        p.put("server", server);
        p.put("force", force);
        return call("server.stop", p).thenApply(m -> null);
    }

    boolean isAlive() {
        return proc != null && proc.isAlive();
    }

    void destroy() {
        if (proc != null)
            proc.destroyForcibly();
    }
}