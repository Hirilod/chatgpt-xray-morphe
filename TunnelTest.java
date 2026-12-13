package app.template.extension;
import java.io.*;
import java.net.*;
import java.util.Set;
import javax.net.ssl.*;
import java.nio.charset.StandardCharsets;

public final class TunnelTest {
    static ByteArrayInputStream request(String host) {
        return new ByteArrayInputStream(("CONNECT "+host+":443 HTTP/1.1\r\nHost: "+host+":443\r\n\r\nDATA").getBytes(StandardCharsets.US_ASCII));
    }
    public static void main(String[] args) throws Exception {
        assert !HttpsTunnel.useXray(false,false);
        assert !HttpsTunnel.useXray(false,true);
        assert !HttpsTunnel.useXray(true,true);
        assert HttpsTunnel.useXray(true,false);
        ByteArrayOutputStream reply=new ByteArrayOutputStream();
        try(Socket blocked=new Socket(Proxy.NO_PROXY)) {
            assert !HttpsTunnel.open(request("example.invalid"),reply,blocked,1,null,Set.of("localhost"));
            assert !blocked.isConnected() && reply.toString().contains("403");
        }
        reply.reset();
        int port;
        try(ServerSocket server=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1")); Socket proxy=new Socket(Proxy.NO_PROXY)) {
            port=server.getLocalPort();
            byte[] auth="Proxy-Authorization: Basic test\r\n\r\n".getBytes(StandardCharsets.US_ASCII);
            ByteArrayInputStream input=request("example.invalid");
            assert HttpsTunnel.open(input,reply,proxy,port,auth,null);
            HttpsTunnel.copy(input,proxy.getOutputStream());
            proxy.shutdownOutput();
            try(Socket peer=server.accept()) {
                assert new String(peer.getInputStream().readAllBytes()).endsWith("\r\nProxy-Authorization: Basic test\r\n\r\nDATA");
            }
        }
        try(Socket failed=new Socket(Proxy.NO_PROXY)) {
            try {HttpsTunnel.open(request("localhost"),reply,failed,port,null,null);throw new AssertionError();}
            catch(ConnectException expected){assert reply.size()==0;}
        }
        System.out.println("Mode matrix, denial, local proxy, payload and unavailable proxy OK");
        if(args.length==0)return;
        try(Socket direct=new Socket(Proxy.NO_PROXY)) {
            ByteArrayInputStream input=request("chatgpt.com");
            assert HttpsTunnel.open(input,reply,direct,-1,null,null);
            assert reply.toString().contains("200") && input.available()==4;
            SSLSocketFactory factory=(SSLSocketFactory)SSLSocketFactory.getDefault();
            try(SSLSocket tls=(SSLSocket)factory.createSocket(direct,"chatgpt.com",443,true)) {
                SSLParameters params=tls.getSSLParameters();
                params.setEndpointIdentificationAlgorithm("HTTPS");
                tls.setSSLParameters(params);
                tls.setSoTimeout(10000);
                tls.getOutputStream().write("GET / HTTP/1.1\r\nHost: chatgpt.com\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                System.out.println(new BufferedReader(new InputStreamReader(tls.getInputStream())).readLine());
            }
        }
    }
}
