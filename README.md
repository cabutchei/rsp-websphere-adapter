
1) Build the bundle:
  mvn -q -DskipTests package
2) Copy the built jar com.github.cabutchei.rsp.websphere-0.1.0-SNAPSHOT.jar to the Felix RSP bundles/ directory (the same dir where other org.jboss.tools.rsp.* bundles live). Restart the RSP.
3) Ensure the scripts/ directory is reachable by your bundle at runtime. For fast dev, run the RSP with working directory at the project root, or change WebSpherePublisher.wsadmin() to resolve scripts from
bundleContext.getDataFile(...) or export them as resources.
4) In VS Code RSP UI, Create New Server → pick WebSphere Traditional (Windows).
5) Fill attributes: - was.home → C: \IBM\WebSphere\AppServer - was.profile → AppSrv01 - was.server → server1 -
was.username / was.password if security enabled
6) Use Start, Stop, Status (state polling via
serverStatus.bat ).
7) For deploy: - Set app.name and commands that call install_app.py / update_app.py temporary command endpoints).
