package com.github.cabutchei.rsp.websphere;


// Reserved for future: if you migrate to using the SPI launchers (IServerStartLauncher/IServerShutdownLauncher)
// you can move the start/stop command construction here. For the 0.26.7 MVP we provide the command via
// getStartLaunchCommand() and execute stop synchronously in the delegate.
public final class WebSphereLaunchers { private WebSphereLaunchers() {} }