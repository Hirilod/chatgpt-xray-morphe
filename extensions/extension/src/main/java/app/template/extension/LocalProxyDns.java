package app.template.extension;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.List;

/** Resolve only the synthetic local proxy. Target hostnames belong in CONNECT. */
public final class LocalProxyDns {
 private LocalProxyDns() {}
 public static List<InetAddress> resolve(String host) throws UnknownHostException {
  if(!"127.0.0.1".equals(host))throw new UnknownHostException("Direct DNS disabled");
  return Collections.singletonList(InetAddress.getByAddress(new byte[]{127,0,0,1}));
 }
}
