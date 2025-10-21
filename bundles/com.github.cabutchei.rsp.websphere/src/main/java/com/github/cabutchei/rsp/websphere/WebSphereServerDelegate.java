package com.github.cabutchei.rsp.websphere;




import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.jboss.tools.rsp.api.dao.Attributes;
import org.jboss.tools.rsp.api.dao.CommandLineDetails;
import org.jboss.tools.rsp.api.dao.LaunchParameters;
import org.jboss.tools.rsp.api.dao.ServerAttributes;
import org.jboss.tools.rsp.api.dao.ServerState;
import org.jboss.tools.rsp.api.dao.StartServerResponse;
import org.jboss.tools.rsp.eclipse.core.runtime.IStatus;
import org.jboss.tools.rsp.eclipse.core.runtime.Status;
import org.jboss.tools.rsp.server.spi.model.polling.IServerStatePoller.SERVER_STATE;
import org.jboss.tools.rsp.server.spi.servertype.CreateServerValidation;
import org.jboss.tools.rsp.server.spi.servertype.IServer;
import org.jboss.tools.rsp.server.spi.servertype.IServerDelegate;
import org.jboss.tools.rsp.server.spi.servertype.IServerPublishModel;




public class WebSphereServerDelegate implements IServerDelegate {
    private AgentClient agent;
    private final IServer server;
    private int runState = SERVER_STATE.UNKNOWN.ordinal();
    private String mode = "run";
    private final Map<String,Object> shared = new HashMap<>();
    private final IServerPublishModel publishModel = new WebSpherePublishModel();
    public WebSphereServerDelegate(IServer server) {
        this.server = server;
    }

// ---- basics ----
    @Override public IServer getServer() {
        return server;
    }
    @Override public int getServerRunState() {
        return runState;
    }
    @Override public String getMode() {
        return mode;
    }
    @Override public Object getSharedData(String k) {
        return shared.get(k);
    }
    @Override public void putSharedData(String k, Object v) {
        shared.put(k, v);
    }
    @Override public void dispose() {
        shared.clear();
    }
    // ---- create/validate ----
    @Override public CreateServerValidation validate() {
        // Minimal validation: ensure required attrs non-empty
        String wasHome = attr(Util.ATTR_WAS_HOME);
        String profile = attr(Util.ATTR_PROFILE);
        String name    = attr(Util.ATTR_SERVER);
        boolean ok = notEmpty(wasHome) && notEmpty(profile) && notEmpty(name);
        IStatus st = new Status(ok?0:4, "com.github.cabutchei.rsp.websphere", ok?"OK":"Missing required attributes");
        return new CreateServerValidation(st, Collections.emptyList());
}
    // ---- lifecycle ----
    @Override
    public StartServerResponse start(String mode) {
        this.mode = mode == null ? "run" : mode;
        // Build a CommandLineDetails (RSP will run it)
        CommandLineDetails details = getStartLaunchCommand(this.mode, new ServerAttributes());
        StartServerResponse resp = new StartServerResponse();
        resp.setDetails(details);
        resp.setStatus(new org.jboss.tools.rsp.api.dao.Status(0, "com.github.cabutchei.rsp.websphere", "Starting"));
        // Proactively mark STARTING; actual state updated by discoverServerState
        this.runState = SERVER_STATE.UNKNOWN.ordinal();
        return resp;
    }

    @Override
    public IStatus stop(boolean force) {
        // Execute stopServer.bat synchronously
        try {
            String wasHome = attr(Util.ATTR_WAS_HOME);
            String profile = attr(Util.ATTR_PROFILE);
            String name = attr(Util.ATTR_SERVER);
            String user = attr(Util.ATTR_USERNAME);
            String pass = attr(Util.ATTR_PASSWORD);
            String exe = Util.winJoin(wasHome, "bin", "stopServer.bat");
            java.util.List<String> cmd = new java.util.ArrayList<>();
            cmd.add(exe);
            cmd.add(name);
            cmd.add("-profileName");
            cmd.add(profile);
            if (notEmpty(user)) {
                cmd.add("-username"); cmd.add(user);
            }
            if (notEmpty(pass)) {
                cmd.add("-password"); cmd.add(pass);
            }
            if (force) {
                cmd.add("-force");
            }
            WindowsCmd.execSync(cmd, new File(Util.winJoin(wasHome, "bin")));
            this.runState = SERVER_STATE.DOWN.ordinal();
            return new Status(0, "com.github.cabutchei.rsp.websphere", "Stopped");
        } catch (Exception e) {
            return new Status(4, "com.github.cabutchei.rsp.websphere", "Stop failed: " + e.getMessage(), e);
        }
    }
    @Override
    public CommandLineDetails getStartLaunchCommand(String mode, ServerAttributes ignored) {
        String wasHome = attr(Util.ATTR_WAS_HOME);
        String profile = attr(Util.ATTR_PROFILE);
        String name    = attr(Util.ATTR_SERVER);
        String exe = Util.winJoin(wasHome, "bin", "startServer.bat");
        String[] cmd = new String[] { exe, name, "-profileName", profile };
        CommandLineDetails d = new CommandLineDetails();
        d.setCmdLine(cmd);
        d.setWorkingDir(Util.winJoin(wasHome, "bin"));
        d.setEnvp(new String[]{});
        return d;
}
    // ---- publishing (MVP: stub OK) ----
    @Override public IServerPublishModel getServerPublishModel() {
        return publishModel;
    }
    @Override public org.jboss.tools.rsp.eclipse.core.runtime.IStatus canAddDeployable(org.jboss.tools.rsp.api.dao.DeployableReference r) {
        return new Status(0, "com.github.cabutchei.rsp.websphere", "OK");
    }
    @Override public org.jboss.tools.rsp.eclipse.core.runtime.IStatus canRemoveDeployable(org.jboss.tools.rsp.api.dao.DeployableReference r) {
        return new Status(0, "com.github.cabutchei.rsp.websphere", "OK");
    }
    @Override public org.jboss.tools.rsp.eclipse.core.runtime.IStatus canPublish() {
        return new Status(0, "com.github.cabutchei.rsp.websphere", "OK");
    }
    @Override public org.jboss.tools.rsp.eclipse.core.runtime.IStatus publish(int kind) {
        return new Status(0, "com.github.cabutchei.rsp.websphere", "No-op publish");
    }
    @Override public int getServerPublishState() {
        return publishModel.getServerPublishState();
    }

// ---- state exposure ----
    @Override
    public ServerState getServerState() {
        ServerState st = new ServerState();
        st.setState(runState);
        st.setPublishState(getServerPublishState());
        st.setRunMode(mode);
        return st;
    }    
    @Override
    public void discoverServerState() {
        try {
            String wasHome = attr(Util.ATTR_WAS_HOME);
            String profile = attr(Util.ATTR_PROFILE);
            String name    = attr(Util.ATTR_SERVER);
            String exe = Util.winJoin(wasHome, "bin", "serverStatus.bat");
            java.util.List<String> cmd = java.util.Arrays.asList(exe, name, "- profileName", profile, "-query");
            String out = WindowsCmd.execCapture(cmd, new File(Util.winJoin(wasHome, "bin")));
            String low = out.toLowerCase();

            if (low.contains("started") || low.contains("running")) runState = SERVER_STATE.UP.ordinal();
            else if (low.contains("stopped") || low.contains("not running")) runState = SERVER_STATE.DOWN.ordinal();
            else runState = SERVER_STATE.UNKNOWN.ordinal();

        } catch (Exception e) {
            runState = SERVER_STATE.UNKNOWN.ordinal();
        }
}
    // ---- client notifications (MVP: OK) ----
    @Override public IStatus clientSetServerStarting(org.jboss.tools.rsp.api.dao.ServerStartingAttributes a) {
        return new Status(0, "com.github.cabutchei.rsp.websphere", "OK");
    }

    @Override public IStatus clientSetServerStarted(org.jboss.tools.rsp.api.dao.LaunchParameters p) {
        return new Status(0, "com.github.cabutchei.rsp.websphere", "OK");
    }

    // ---- actions & updates (not used in MVP) ----
    @Override public org.jboss.tools.rsp.api.dao.Attributes listDeploymentOptions() {
        return new Attributes();
    }

    @Override public org.jboss.tools.rsp.api.dao.ListServerActionResponse listServerActions() {
        return new org.jboss.tools.rsp.api.dao.ListServerActionResponse();
    }

    @Override public org.jboss.tools.rsp.api.dao.WorkflowResponse executeServerAction(org.jboss.tools.rsp.api.dao.ServerActionRequest r) {
        return new org.jboss.tools.rsp.api.dao.WorkflowResponse();
    }

    @Override public void updateServer(IServer srv, org.jboss.tools.rsp.api.dao.UpdateServerResponse r) { };
    @Override public void setDefaults(org.jboss.tools.rsp.server.spi.servertype.IServerWorkingCopy wc) { };
    @Override public void setDependentDefaults(org.jboss.tools.rsp.server.spi.servertype.IServerWorkingCopy wc) { };

     // ---- helpers ----
    private String attr(String k) {
        // Attributes are stored on the IServer / working copy; for MVP assume JSON load already done
        // and fetch via system properties as a fallback during manual tests
        try {
            String v = server.getAttribute(k, (String) null); // <-- correct 0.26.7 API
            if (v != null) return v;
        } catch (Throwable ignore) { }
        String v = System.getProperty(k);
        return v == null ? "" : v;
    }
    private static boolean notEmpty(String s) {
        return s != null && !  s.isEmpty();
    }

    private void ensureAgentConnected() {
        try {
            if (agent == null){
                agent = new AgentClient(new java.io.File(System.getProperty("was.agent.jar","services/was-agent/target/was-agent-0.1.0-SNAPSHOT.jar")));
            }
            agent.start();
            // You can fetch these from attributes
            String host = "localhost"; int soap = Integer.parseInt(System.getProperty("was.soap.port","8880"));
            String user = attr(Util.ATTR_USERNAME); String pass = attr(Util.ATTR_PASSWORD);
            String ssl = System.getProperty("was.ssl.client.props");
            agent.connect(host, soap, user, pass, ssl);
        } catch (Exception e) { /* log and keep going; fallback is serverStatus.bat */ }
    }
}
