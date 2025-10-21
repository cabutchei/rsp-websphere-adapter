package com.github.cabutchei.rsp.websphere;




import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.eclipse.lsp4j.jsonrpc.Launcher;
import org.eclipse.lsp4j.jsonrpc.services.JsonNotification;
import org.eclipse.lsp4j.jsonrpc.services.JsonRequest;




class AgentClient {
    private final Listener listener;
    private Process process;
    private AgentRemote remote;
    private volatile EventServer lastServerEvent;
    private volatile EventApp lastAppEvent;

    AgentClient(Listener listener) {
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    public synchronized void start(File jar, List<String> javaOptions) throws IOException {
        Objects.requireNonNull(jar, "jar");
        if (!jar.isFile()) {
            throw new IOException("Agent jar not found: " + jar.getAbsolutePath());
        }

        if (isAlive()) {
            return;
        }

        stop();

        List<String> cmd = new ArrayList<>();
        cmd.add("java");
        if (javaOptions != null) {
            for (String opt : javaOptions) {
                if (opt != null && !opt.isBlank()) {
                    cmd.add(opt);
                }
            }
        }
        cmd.add("-jar");
        cmd.add(jar.getAbsolutePath());

        ProcessBuilder pb = new ProcessBuilder(cmd);
        File parent = jar.getParentFile();
        if (parent != null && parent.isDirectory()) {
            pb.directory(parent);
        }
        pb.redirectErrorStream(true);
        this.process = pb.start();

        ClientNotifications localService = new ClientNotifications();
        Launcher<AgentRemote> launcher = Launcher.createLauncher(
            localService,
            AgentRemote.class,
            processInput(),
            processOutput()
        );
        this.remote = launcher.getRemoteProxy();
        launcher.startListening();
    }

    public CompletableFuture<Void> subscribe(String cell, String node, String server) {
        return remote().subscribe(new SubscribeParams(cell, node, server));
    }

    public CompletableFuture<Void> appStart(String appName) {
        return remote().appStart(new AppParams(appName, null));
    }

    public CompletableFuture<Void> appStop(String appName, boolean force) {
        return remote().appStop(new AppParams(appName, force));
    }

    public CompletableFuture<Void> serverStop(String cell, String node, String server, boolean force) {
        return remote().serverStop(new ServerStopParams(cell, node, server, force));
    }

    public CompletableFuture<EventServer> stateGet(String cell, String node, String server) {
        return remote().stateGet(new StateParams(cell, node, server));
    }

    public CompletableFuture<String> ping() {
        return remote().ping();
    }

    public boolean isAlive() {
        return process != null && process.isAlive();
    }

    public synchronized void stop() {
        if (process != null) {
            process.destroy();
            process = null;
        }
        remote = null;
    }

    public synchronized void destroy() {
        if (process != null) {
            process.destroyForcibly();
            process = null;
        }
        remote = null;
    }

    public EventServer getLastServerEvent() {
        return lastServerEvent;
    }

    public EventApp getLastAppEvent() {
        return lastAppEvent;
    }

    private InputStream processInput() {
        return process.getInputStream();
    }

    private OutputStream processOutput() {
        return process.getOutputStream();
    }

    private AgentRemote remote() {
        AgentRemote r = remote;
        if (r == null) {
            throw new IllegalStateException("Agent is not started");
        }
        return r;
    }

    private final class ClientNotifications implements AgentNotifications {
        @Override
        public void event_server(EventServer event) {
            lastServerEvent = event;
            listener.onServer(event);
        }

        @Override
        public void event_app(EventApp event) {
            lastAppEvent = event;
            listener.onApp(event);
        }

        @Override
        public void event_log(EventLog event) {
            listener.onLog(event);
        }
    }

    private interface AgentNotifications {
        @JsonNotification("agent/event.server")
        void event_server(EventServer event);

        @JsonNotification("agent/event.app")
        void event_app(EventApp event);

        @JsonNotification("agent/event.log")
        void event_log(EventLog event);
    }

    private interface AgentRemote {
        @JsonRequest("agent/subscribe")
        CompletableFuture<Void> subscribe(SubscribeParams params);

        @JsonRequest("agent/app.start")
        CompletableFuture<Void> appStart(AppParams params);

        @JsonRequest("agent/app.stop")
        CompletableFuture<Void> appStop(AppParams params);

        @JsonRequest("agent/server.stop")
        CompletableFuture<Void> serverStop(ServerStopParams params);

        @JsonRequest("agent/state.get")
        CompletableFuture<EventServer> stateGet(StateParams params);

        @JsonRequest("agent/ping")
        CompletableFuture<String> ping();
    }

    private static final class SubscribeParams {
        @SuppressWarnings("unused")
        public String cell;
        @SuppressWarnings("unused")
        public String node;
        @SuppressWarnings("unused")
        public String server;

        SubscribeParams(String cell, String node, String server) {
            this.cell = cell;
            this.node = node;
            this.server = server;
        }
    }

    private static final class AppParams {
        @SuppressWarnings("unused")
        public String appName;
        @SuppressWarnings("unused")
        public Boolean force;

        AppParams(String appName, Boolean force) {
            this.appName = appName;
            this.force = force;
        }
    }

    private static final class ServerStopParams {
        @SuppressWarnings("unused")
        public String cell;
        @SuppressWarnings("unused")
        public String node;
        @SuppressWarnings("unused")
        public String server;
        @SuppressWarnings("unused")
        public Boolean force;

        ServerStopParams(String cell, String node, String server, boolean force) {
            this.cell = cell;
            this.node = node;
            this.server = server;
            this.force = force;
        }
    }

    private static final class StateParams {
        @SuppressWarnings("unused")
        public String cell;
        @SuppressWarnings("unused")
        public String node;
        @SuppressWarnings("unused")
        public String server;

        StateParams(String cell, String node, String server) {
            this.cell = cell;
            this.node = node;
            this.server = server;
        }
    }

    public static class EventServer {
        public String state;
        public String message;
    }

    public static class EventApp {
        public String appName;
        public String state;
        public String message;
    }

    public static class EventLog {
        public String level;
        public String message;
    }

    interface Listener {
        void onServer(EventServer event);
        void onApp(EventApp event);
        default void onLog(EventLog event) { }
    }
}
