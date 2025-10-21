package com.github.cabutchei.wasagent;

import org.eclipse.lsp4j.jsonrpc.Launcher;
import org.eclipse.lsp4j.jsonrpc.services.JsonNotification;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.Future;

public class AgentMain {
    public static void main(String[] args) throws Exception {
        // RpcIO io = new RpcIO(System.in, System.out);
        // new Agent(io).loop();
        InputStream in = System.in;
        OutputStream out = System.out;

        WasJmx jmx = new WasJmx();                    // implements IBM AdminClient ops
        AgentService svc = new AgentService(jmx);     // JSON-RPC endpoints

        var launcher = Launcher.createLauncher(
            svc, AgentClient.class, in, out);

        // give service a way to notify client
        svc.setClient(launcher.getRemoteProxy());

        // start async: also kick off JMX state listener
        Future<Void> fut = launcher.startListening();
        svc.startBackgroundMonitors();
        fut.get(); // block
    }

    public interface AgentClient {
        @JsonNotification("agent/event.server")
        void event_server(EventServer ev);

        @JsonNotification("agent/event.app")
        void event_app(EventApp ev);

        @JsonNotification("agent/event.log")
        void event_log(EventLog ev);
    }
}
