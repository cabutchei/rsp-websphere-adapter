package com.github.cabutchei.rsp.websphere;


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


import org.jboss.tools.rsp.api.dao.DeployableReference;
import org.jboss.tools.rsp.api.dao.DeployableState;
import org.jboss.tools.rsp.eclipse.core.runtime.IStatus;
import org.jboss.tools.rsp.eclipse.core.runtime.Status;
import org.jboss.tools.rsp.server.spi.servertype.IDeployableDelta;
import org.jboss.tools.rsp.server.spi.servertype.IDeploymentAssemblyMapping;
import org.jboss.tools.rsp.server.spi.servertype.IServerPublishModel;


public class WebSpherePublishModel implements IServerPublishModel {
    private final List<DeployableState> states = new ArrayList<>();
    private volatile int serverPublishState = 0; // unknown

    @Override public IDeployableDelta getDeployableResourceDelta(DeployableReference ref) {
        return null;
    }
    @Override public IDeploymentAssemblyMapping[] getDeployableResourceMappings(DeployableReference ref) {
        return new IDeploymentAssemblyMapping[0];
    }
    @Override public IStatus addDeployable(DeployableReference ref) {
        return new Status(0, "com.github.cabutchei.rsp.websphere", "OK");
    }
    @Override public boolean contains(DeployableReference ref) {
        return false;
    }
    @Override public IStatus removeDeployable(DeployableReference ref) {
        return new Status(0, "com.github.cabutchei.rsp.websphere", "OK");
    }
    @Override public List<DeployableState> getDeployableStates() {
        return Collections.unmodifiableList(states);
    }
    @Override
    public List<DeployableState> getDeployableStatesWithOptions() {
        return Collections.unmodifiableList(states);
    }

    @Override
    public void initialize(List<DeployableReference> refs) {
        // MVP: no cache; keep states empty (RSP tolerates this)
        states.clear();
    }
    @Override public void setDeployablePublishState(DeployableReference ref, int state) { /* no-op */ }
    @Override public void setDeployableState(DeployableReference ref, int state) { /* no-op */ }
    @Override public DeployableState getDeployableState(DeployableReference ref) { return null; }
    @Override public DeployableReference fillOptionsFromCache(DeployableReference ref) { return ref; }
    @Override public void deployableRemoved(DeployableReference ref) { }
    @Override public void setServerPublishState(int state, boolean fire) { serverPublishState = state; }
    @Override public int getServerPublishState() { return serverPublishState; }
    @Override public void updateServerPublishStateFromDeployments(boolean fire) { }

}