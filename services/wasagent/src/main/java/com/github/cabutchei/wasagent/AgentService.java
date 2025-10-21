package com.github.cabutchei.wasagent;

import com.github.cabutchei.wasagent.AgentMain.AgentClient;
import org.eclipse.lsp4j.jsonrpc.services.JsonRequest;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public class AgentService {
    private final WasJmx jmx;
    private AgentClient client;

    public AgentService(WasJmx jmx) {
        this.jmx = jmx;
    }

    public void setClient(AgentClient c) {
        this.client = c;
    }

    // ---------- Requests ----------
    public static class SubscribeParams {
        public String cell, node, server;
    }

    @JsonRequest("agent/subscribe")
    public CompletableFuture<Void> subscribe(SubscribeParams p) {
        return CompletableFuture
                .runAsync(() -> jmx.connectAndSubscribe(p.cell, p.node, p.server, this::emitServer, this::emitApp));
    }

    public static class AppParams {
        public String appName;
        public Boolean force;
    }

    @JsonRequest("agent/app.start")
    public CompletableFuture<Void> appStart(AppParams p) {
        return CompletableFuture.runAsync(() -> jmx.startApplication(p.appName, this::emitApp));
    }

    @JsonRequest("agent/app.stop")
    public CompletableFuture<Void> appStop(AppParams p) {
        return CompletableFuture
                .runAsync(() -> jmx.stopApplication(p.appName, p.force != null && p.force, this::emitApp));
    }

    public static class ServerStopParams {
        public String cell, node, server;
        public Boolean force;
    }

    @JsonRequest("agent/server.stop")
    public CompletableFuture<Void> serverStop(ServerStopParams p) {
        return CompletableFuture.runAsync(() -> {
            try {
                jmx.stopServer(
                    p.cell,
                    p.node,
                    p.server,
                    p.force != null && p.force
                );
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        });
    }

    public static class StateParams {
        public String cell, node, server;
    }

    @JsonRequest("agent/state.get")
    public CompletableFuture<EventServer> stateGet(StateParams p) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String state = jmx.getServerState(p.cell, p.node, p.server);
                return new EventServer(state, null);
            } catch (Exception e) {
                return new EventServer("UNKNOWN", e.getMessage());
            }
        });
    }

    @JsonRequest("agent/ping")
    public CompletableFuture<String> ping() {
        return CompletableFuture.completedFuture("pong");
    }

    // ---------- Background ----------
    public void startBackgroundMonitors() {
        // If you also want log tailing / polling, kick it here
        jmx.startServerStateWatch(this::emitServer);
    }

    // ---------- Emit helpers ----------
    private void emitServer(EventServer ev) {
        if (client != null)
            client.event_server(ev);
    }

    private void emitApp(EventApp ev) {
        if (client != null)
            client.event_app(ev);
    }

    public void log(String level, String msg) {
        if (client != null)
            client.event_log(new EventLog(level, msg));
    }
}
