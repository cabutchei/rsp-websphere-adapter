package com.github.cabutchei.rsp.websphere;




import java.io.*;
import java.nio.charset.Charset;
import java.util.List;


final class WindowsCmd {
private WindowsCmd() {}


static void execSync(List<String> cmd, File cwd) throws IOException, InterruptedException {
ProcessBuilder pb = new ProcessBuilder(cmd);
pb.directory(cwd);
pb.redirectErrorStream(true);
Process p = pb.start();
try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), Charset.defaultCharset()))) {
while (r.readLine() != null) { /* swallow or route to RSP log if desired */ }
}
int code = p.waitFor();
if (code != 0) throw new IOException("Process exit code="+code);
}


static String execCapture(List<String> cmd, File cwd) throws IOException, InterruptedException {
ProcessBuilder pb = new ProcessBuilder(cmd);
pb.directory(cwd);
pb.redirectErrorStream(true);
Process p = pb.start();
ByteArrayOutputStream baos = new ByteArrayOutputStream();
try (InputStream in = p.getInputStream()) { in.transferTo(baos); }
int code = p.waitFor();
String out = baos.toString();
if (code != 0) throw new IOException("Non-zero exit: " + code + "\n" + out);
return out;
}
}