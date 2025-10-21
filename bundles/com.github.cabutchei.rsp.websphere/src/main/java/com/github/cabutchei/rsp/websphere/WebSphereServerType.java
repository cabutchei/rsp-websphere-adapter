package com.github.cabutchei.rsp.websphere;




import org.jboss.tools.rsp.api.dao.Attribute;
import org.jboss.tools.rsp.api.dao.Attributes;
import org.jboss.tools.rsp.api.dao.ServerType;
import org.jboss.tools.rsp.api.dao.util.CreateServerAttributesUtility;
import org.jboss.tools.rsp.server.spi.servertype.AbstractServerType;
import org.jboss.tools.rsp.server.spi.servertype.IServer;
import org.jboss.tools.rsp.server.spi.servertype.IServerDelegate;
import org.jboss.tools.rsp.server.spi.servertype.IServerType;
import org.osgi.service.component.annotations.Component;




@Component(service = IServerType.class)
public class WebSphereServerType extends AbstractServerType {
    public WebSphereServerType() {
        super(Util.TYPE_ID, Util.TYPE_NAME, Util.TYPE_DESC);
    }
    @Override
    public IServerDelegate createServerDelegate(IServer server) {
        return new WebSphereServerDelegate(server);
    }
    @Override
    public Attributes getRequiredAttributes() {
        CreateServerAttributesUtility u = new CreateServerAttributesUtility();
        u.addAttribute(Util.ATTR_WAS_HOME, "WAS_HOME", "C:\\IBM\\WebSphere\\AppServer", true);
        u.addAttribute(Util.ATTR_PROFILE, "Profile name","AppSrv01", true);
        u.addAttribute(Util.ATTR_SERVER, "Server name", "server1",  true);
        return u.toPojo();
    }

    @Override
    public Attributes getOptionalAttributes() {
        CreateServerAttributesUtility u = new CreateServerAttributesUtility();
        u.addAttribute(Util.ATTR_USERNAME, "Admin username", "", false, true /* secret */);
        u.addAttribute(Util.ATTR_PASSWORD, "Admin password", "", false, true /* secret */);
        u.addAttribute(Util.ATTR_TIMEOUT_SEC,  "Timeout (sec)", "300", false);
        return u.toPojo();
    }
    @Override
    public Attributes getRequiredLaunchAttributes() {
        return new CreateServerAttributesUtility().toPojo();
    }
    @Override
    public Attributes getOptionalLaunchAttributes() {
        return new CreateServerAttributesUtility().toPojo();
    }

}