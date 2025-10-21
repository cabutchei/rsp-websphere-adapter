package com.github.cabutchei.rsp.websphere;




import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.jboss.tools.rsp.api.dao.Attributes;
import org.jboss.tools.rsp.api.dao.CommandLineDetails;
import org.jboss.tools.rsp.api.dao.LaunchParameters;
import org.jboss.tools.rsp.api.dao.ServerActionRequest;
import org.jboss.tools.rsp.api.dao.ServerAttributes;
import org.jboss.tools.rsp.api.dao.ServerState;
import org.jboss.tools.rsp.api.dao.StartServerResponse;
import org.jboss.tools.rsp.api.dao.WorkflowResponse;
import org.jboss.tools.rsp.eclipse.core.runtime.IStatus;
import org.jboss.tools.rsp.eclipse.core.runtime.Status;
import org.jboss.tools.rsp.server.spi.model.polling.IServerStatePoller.SERVER_STATE;
import org.jboss.tools.rsp.server.spi.servertype.CreateServerValidation;
import org.jboss.tools.rsp.server.spi.servertype.IServer;
import org.jboss.tools.rsp.server.spi.servertype.IServerDelegate;
import org.jboss.tools.rsp.server.spi.servertype.IServerPublishModel;
import org.jboss.tools.rsp.server.spi.servertype.IServerWorkingCopy;




public class WebSphereServerDelegate implements IServerDelegate {
    private static final long AGENT_TIMEOUT_SECONDS = 30;
    private static final String DEFAULT_AGENT_JAR = "services/wasagent/target/was-agent-0.1.0-SNAPSHOT.jar";

    private final IServer server;
    private final Map<String, Object> shared = new ConcurrentHashMap<>();
    private final IServerPublishModel publishModel = new WebSpherePublishModel();
    private volatile int runState = SERVER_STATE.UNKNOWN.ordinal();
    private volatile String mode = "run";

    private AgentClient agent;
    private boolean agentSubscribed;
    private volatile AgentClient.EventServer lastAgentEvent;

    public WebSphereServerDelegate(IServer server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    private synchronized AgentClient ensureAgentReady() throws Exception {
        if (agent == null) {
            agent = new AgentClient(new AgentClient.Listener() {
                @Override
                public void onServer(AgentClient.EventServer event) {
                    applyServerEvent(event);
                }

                @Override
                public void onApp(AgentClient.EventApp event) {
                    // TODO: surface as publish status events when tooling path is ready
                }
            });
            agentSubscribed = false;
        }

        if (!agent.isAlive()) {
            File jar = resolveAgentJar();
            agent.start(jar, buildAgentJavaOptions());
            agentSubscribed = false;
        }

        if (!agentSubscribed) {
            String cell = attrNullable("was.cell");
            String node = attrNullable(Util.ATTR_PROFILE);
            String srv = attrNullable(Util.ATTR_SERVER);
            try {
                agent.ping().get(AGENT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                agent.subscribe(cell, node, srv).get(AGENT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                agentSubscribed = true;
            } catch (Exception e) {
                agent.destroy();
                agentSubscribed = false;
                throw e;
            }
        }

        return agent;
    }

    private List<String> buildAgentJavaOptions() {
        List<String> opts = new ArrayList<>();
        addJavaProperty(opts, "was.host", attrOrDefault("was.host", "localhost"));
        addJavaProperty(opts, "was.port", attrOrDefault("was.port", "8879"));
        addJavaProperty(opts, "was.profile", attrNullable(Util.ATTR_PROFILE));
        addJavaProperty(opts, "was.server", attrNullable(Util.ATTR_SERVER));
        addJavaProperty(opts, "was.node", attrNullable("was.node"));
        addJavaProperty(opts, "was.username", attrNullable(Util.ATTR_USERNAME));
        addJavaProperty(opts, "was.password", attrNullable(Util.ATTR_PASSWORD));
        addJavaProperty(opts, "was.ssl.client.props", attrNullable("was.ssl.client.props"));
        return opts;
    }

    private static void addJavaProperty(List<String> opts, String key, String value) {
        if (value != null && !value.isBlank()) {
            opts.add("-D" + key + "=" + value);
        }
    }

    private File resolveAgentJar() throws IOException {
        String override = attrNullable("was.agent.jar");
        if (override != null && !override.isBlank()) {
            return new File(override);
        }
        File candidate = new File(DEFAULT_AGENT_JAR);
        if (!candidate.isFile()) {
            throw new IOException("Agent jar not found. Set -Dwas.agent.jar or configure the server attribute.");
        }
        return candidate;
    }

    private void applyServerEvent(AgentClient.EventServer event) {
        lastAgentEvent = event;
        updateRunState(event == null ? null : event.state);
    }

    private void updateRunState(String state) {
        setRunState(mapServerState(state));
    }

    private void setRunState(SERVER_STATE state) {
        runState = state.ordinal();
    }

    private static SERVER_STATE mapServerState(String state) {
        if (state == null) {
            return SERVER_STATE.UNKNOWN;
        }
        switch (state.toUpperCase(Locale.ROOT)) {
            case "UP":
            case "STARTED":
                return SERVER_STATE.UP;
            case "DOWN":
            case "STOPPED":
                return SERVER_STATE.DOWN;
            case "STARTING":
            case "STOPPING":
            default:
                return SERVER_STATE.UNKNOWN;
        }
    }

    // ---- actions exposed to RSP clients ----
    public CompletableFuture<Void> startApp(String app) {
        try {
            return ensureAgentReady().appStart(app);
        } catch (Exception e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    public CompletableFuture<Void> stopApp(String app, boolean force) {
        try {
            return ensureAgentReady().appStop(app, force);
        } catch (Exception e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    // ---- IServerDelegate basics ----
    @Override
    public IServer getServer() {
        return server;
    }

    @Override
    public int getServerRunState() {
        return runState;
    }

    @Override
    public String getMode() {
        return mode;
    }

    @Override
    public Object getSharedData(String key) {
        return shared.get(key);
    }

    @Override
    public void putSharedData(String key, Object value) {
        if (value == null) {
            shared.remove(key);
        } else {
            shared.put(key, value);
        }
    }

    @Override
    public void dispose() {
        shared.clear();
        if (agent != null) {
            agent.destroy();
            agent = null;
        }
        agentSubscribed = false;
        lastAgentEvent = null;
    }

    @Override
    public CreateServerValidation validate() {
        String wasHome = attr(Util.ATTR_WAS_HOME);
        String profile = attr(Util.ATTR_PROFILE);
        String name = attr(Util.ATTR_SERVER);
        boolean ok = notEmpty(wasHome) && notEmpty(profile) && notEmpty(name);
        IStatus status = new Status(ok ? IStatus.OK : IStatus.ERROR,
            "com.github.cabutchei.rsp.websphere",
            ok ? "OK" : "Missing required attributes");
        return new CreateServerValidation(status, Collections.emptyList());
    }

    @Override
    public StartServerResponse start(String requestedMode) {
        this.mode = requestedMode == null ? "run" : requestedMode;
        StartServerResponse resp = new StartServerResponse();
        CommandLineDetails details = getStartLaunchCommand(this.mode, new ServerAttributes());
        resp.setDetails(details);
        resp.setStatus(new org.jboss.tools.rsp.api.dao.Status(
            IStatus.OK,
            "com.github.cabutchei.rsp.websphere",
            "Starting WebSphere server"));
        setRunState(SERVER_STATE.UNKNOWN);
        return resp;
    }

    @Override
    public IStatus stop(boolean force) {
        try {
            AgentClient client = ensureAgentReady();
            String cell = attrNullable("was.cell");
            String node = attrNullable(Util.ATTR_PROFILE);
            String serverName = attrNullable(Util.ATTR_SERVER);
            client.serverStop(cell, node, serverName, force).get(60, TimeUnit.SECONDS);
            setRunState(SERVER_STATE.DOWN);
            return new Status(IStatus.OK, "com.github.cabutchei.rsp.websphere", "Stopped via agent");
        } catch (Exception e) {
            return superStopWithBat(force);
        }
    }

    public IStatus superStopWithBat(boolean force) {
        try {
            String wasHome = attr(Util.ATTR_WAS_HOME);
            String profile = attr(Util.ATTR_PROFILE);
            String name = attr(Util.ATTR_SERVER);
            String user = attr(Util.ATTR_USERNAME);
            String pass = attr(Util.ATTR_PASSWORD);
            String exe = Util.winJoin(wasHome, "bin", "stopServer.bat");
            List<String> cmd = new ArrayList<>();
            cmd.add(exe);
            cmd.add(name);
            cmd.add("-profileName");
            cmd.add(profile);
            if (notEmpty(user)) {
                cmd.add("-username");
                cmd.add(user);
            }
            if (notEmpty(pass)) {
                cmd.add("-password");
                cmd.add(pass);
            }
            if (force) {
                cmd.add("-force");
            }
            WindowsCmd.execSync(cmd, new File(Util.winJoin(wasHome, "bin")));
            setRunState(SERVER_STATE.DOWN);
            return new Status(IStatus.OK, "com.github.cabutchei.rsp.websphere", "Stopped via scripts");
        } catch (Exception e) {
            return new Status(IStatus.ERROR, "com.github.cabutchei.rsp.websphere", "Stop failed: " + e.getMessage(), e);
        }
    }

    @Override
    public CommandLineDetails getStartLaunchCommand(String launchMode, ServerAttributes ignored) {
        String wasHome = attr(Util.ATTR_WAS_HOME);
        String profile = attr(Util.ATTR_PROFILE);
        String name = attr(Util.ATTR_SERVER);
        String exe = Util.winJoin(wasHome, "bin", "startServer.bat");
        String[] cmd = new String[] { exe, name, "-profileName", profile };
        CommandLineDetails details = new CommandLineDetails();
        details.setCmdLine(cmd);
        details.setWorkingDir(Util.winJoin(wasHome, "bin"));
        details.setEnvp(new String[0]);
        return details;
    }

    // ---- publish support ----
    @Override
    public IServerPublishModel getServerPublishModel() {
        return publishModel;
    }

    @Override
    public IStatus canAddDeployable(org.jboss.tools.rsp.api.dao.DeployableReference ref) {
        return new Status(IStatus.OK, "com.github.cabutchei.rsp.websphere", "OK");
    }

    @Override
    public IStatus canRemoveDeployable(org.jboss.tools.rsp.api.dao.DeployableReference ref) {
        return new Status(IStatus.OK, "com.github.cabutchei.rsp.websphere", "OK");
    }

    @Override
    public IStatus canPublish() {
        return new Status(IStatus.OK, "com.github.cabutchei.rsp.websphere", "OK");
    }

    @Override
    public IStatus publish(int kind) {
        return new Status(IStatus.OK, "com.github.cabutchei.rsp.websphere", "No-op publish");
    }

    @Override
    public int getServerPublishState() {
        return publishModel.getServerPublishState();
    }

    // ---- state exposure ----
    @Override
    public ServerState getServerState() {
        ServerState state = new ServerState();
        state.setState(runState);
        state.setPublishState(getServerPublishState());
        state.setRunMode(mode);
        return state;
    }

    @Override
    public void discoverServerState() {
        String cell = attrNullable("was.cell");
        String node = attrNullable(Util.ATTR_PROFILE);
        String serverName = attrNullable(Util.ATTR_SERVER);

        if (agent != null && agent.isAlive()) {
            try {
                AgentClient.EventServer result = agent.stateGet(cell, node, serverName)
                    .get(AGENT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (result != null) {
                    applyServerEvent(result);
                    return;
                }
            } catch (Exception ignore) {
                AgentClient.EventServer last = lastAgentEvent;
                if (last != null) {
                    applyServerEvent(last);
                    return;
                }
            }
        }

        fallbackDiscoverWithScript();
    }

    private void fallbackDiscoverWithScript() {
        try {
            String wasHome = attr(Util.ATTR_WAS_HOME);
            String profile = attr(Util.ATTR_PROFILE);
            String name = attr(Util.ATTR_SERVER);
            String exe = Util.winJoin(wasHome, "bin", "serverStatus.bat");
            List<String> cmd = List.of(exe, name, "-profileName", profile, "-query");
            String out = WindowsCmd.execCapture(cmd, new File(Util.winJoin(wasHome, "bin")));
            String lower = out.toLowerCase(Locale.ROOT);
            if (lower.contains("started") || lower.contains("running")) {
                setRunState(SERVER_STATE.UP);
            } else if (lower.contains("stopped") || lower.contains("not running")) {
                setRunState(SERVER_STATE.DOWN);
            } else {
                setRunState(SERVER_STATE.UNKNOWN);
            }
        } catch (Exception e) {
            setRunState(SERVER_STATE.UNKNOWN);
        }
    }

    // ---- client notifications (unused) ----
    @Override
    public IStatus clientSetServerStarting(org.jboss.tools.rsp.api.dao.ServerStartingAttributes attrs) {
        return new Status(IStatus.OK, "com.github.cabutchei.rsp.websphere", "OK");
    }

    @Override
    public IStatus clientSetServerStarted(LaunchParameters params) {
        return new Status(IStatus.OK, "com.github.cabutchei.rsp.websphere", "OK");
    }

    // ---- actions & updates ----
    @Override
    public Attributes listDeploymentOptions() {
        return new Attributes();
    }

    @Override
    public org.jboss.tools.rsp.api.dao.ListServerActionResponse listServerActions() {
        return new org.jboss.tools.rsp.api.dao.ListServerActionResponse();
    }

    @Override
    public WorkflowResponse executeServerAction(ServerActionRequest request) {
        return new WorkflowResponse();
    }

    @Override
    public void updateServer(IServer server, org.jboss.tools.rsp.api.dao.UpdateServerResponse response) {
        // no-op
    }

    @Override
    public void setDefaults(IServerWorkingCopy workingCopy) {
        // no-op
    }

    @Override
    public void setDependentDefaults(IServerWorkingCopy workingCopy) {
        // no-op
    }

    // ---- helper methods ----
    private String attr(String key) {
        String value = attrNullable(key);
        return value == null ? "" : value;
    }

    private String attrOrDefault(String key, String fallback) {
        String value = attrNullable(key);
        return (value == null || value.isBlank()) ? fallback : value;
    }

    private String attrNullable(String key) {
        try {
            String fromServer = server.getAttribute(key, (String) null);
            if (fromServer != null && !fromServer.isBlank()) {
                return fromServer;
            }
        } catch (Throwable ignore) {
            // attribute lookup failed; fall back to system property
        }
        String fromSys = System.getProperty(key);
        return (fromSys == null || fromSys.isBlank()) ? null : fromSys;
    }

    private static boolean notEmpty(String value) {
        return value != null && !value.isEmpty();
    }
}
