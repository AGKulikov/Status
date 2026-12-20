/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import javax.net.ssl.*;
import java.io.*;
import java.nio.file.Files;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.Base64;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.*;

/** Loopback TLS with temporary machine-generated EC identity, no Android or iPhone credentials. */
public final class DriveHostTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private static final String DRIVE = "X-Natro-Drive: 1\r\n";
    private SSLContext tls;
    private X509Certificate leaf;

    @Test public void oneUseExpiryAndIndependentGrant() {
        AtomicReference<String> disk = new AtomicReference<>("");
        DrivePairing access = new DrivePairing("", h -> { disk.set(h); return true; });
        access.start(0);
        String expired = access.pin(1);
        assertNull(access.pair(expired, 300_000));
        access.start(400_000);
        String right = access.pin(400_001);
        for(int i = 0; i < 5; i++) assertNull(access.pair("wrong",400_002+i));
        assertNull(access.pair(right,400_008));
        access.start(500_000);
        String code = access.pin(500_001);
        String token = access.pair(code,500_002);
        assertNotNull(token);
        assertNotEquals(token, disk.get());
        assertNull(access.pair(code,500_003));
        assertTrue(access.authorized(token));
        LanPairing browser = new LanPairing(1);
        assertFalse(browser.authorized(token,2));
        assertFalse(access.authorized(browser.pair(browser.pin(),2)));
        access.stop();
        assertFalse(access.authorized(token));
        DrivePairing again = new DrivePairing(disk.get(), h -> { disk.set(h);return true; });
        assertTrue(again.authorized(token));
        again.start(600_000);
        String next = again.pair(again.pin(600_001),600_002);
        assertTrue(again.authorized(next));
        assertFalse(again.authorized(token));
        assertTrue(again.revoke());
        assertEquals("", disk.get());
        assertFalse(again.authorized(next));
    }
    @Test public void failedCommitDoesNotIssueGrant() {
        DrivePairing p = new DrivePairing("", h -> false);
        p.start(0);
        assertThrows(IllegalStateException.class, () -> p.pair(p.pin(1),2));
        assertFalse(p.paired());
        assertEquals("", p.pin(3));
    }
    private SSLContext fixture() throws Exception {
        File file = new File(folder.getRoot(), "tls.p12");
        String pass = java.util.UUID.randomUUID().toString();
        String tool = new File(System.getProperty("java.home"),"bin/keytool").getPath();
        Process proc = new ProcessBuilder(tool, "-genkeypair", "-alias", "local", "-keyalg", "EC",
                "-groupname", "secp256r1", "-storetype", "PKCS12", "-keystore", file.getPath(),
                "-storepass", pass, "-dname", "CN=Natro-Test", "-validity", "1").redirectErrorStream(true).start();
        assertEquals(0,proc.waitFor());
        KeyStore keys = KeyStore.getInstance("PKCS12");
        try(InputStream in = Files.newInputStream(file.toPath())) { keys.load(in,pass.toCharArray()); }
        leaf = (X509Certificate) keys.getCertificate("local");
        KeyManagerFactory km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        km.init(keys,pass.toCharArray());
        TrustManagerFactory tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tm.init(keys);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(km.getKeyManagers(),tm.getTrustManagers(),null);
        return ctx;
    }
    private String request(int port, String request, String headers, String body, int status) throws Exception {
        try (SSLSocket socket = (SSLSocket) tls.getSocketFactory().createSocket("127.0.0.1",port)) {
            socket.setEnabledProtocols(new String[]{"TLSv1.2"});
            socket.setSoTimeout(5000);
            socket.startHandshake();
            socket.getOutputStream().write((request+" HTTP/1.1\r\nHost: 127.0.0.1:"+port+"\r\n"
                    +headers+"Content-Length: "+body.getBytes(UTF_8).length+"\r\n\r\n"+body).getBytes(UTF_8));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int n;
            while((n=socket.getInputStream().read(buffer))!=-1) out.write(buffer,0,n);
            String result = out.toString("UTF-8");
            assertTrue(result.split("\r\n")[0], result.startsWith("HTTP/1.1 "+status+" "));
            String[] parts = result.split("\r\n\r\n",2);
            assertTrue(parts[0].contains("Content-Length: "+parts[1].getBytes(UTF_8).length+"\r\n"));
            return parts[1];
        }
    }
    @Test public void legacyUpgradeRequiresFailedCheckAndExplicitUnpairedWindow() {
        SSLException failure = new SSLHandshakeException("server signing");
        assertTrue(DriveTls.mayUpgrade(failure, false, true, true));
        assertFalse(DriveTls.mayUpgrade(new java.net.BindException(), false, true, true));
        assertFalse(DriveTls.mayUpgrade(new java.net.SocketTimeoutException(), false, true, true));
        assertFalse(DriveTls.mayUpgrade(failure, true, true, true));
        assertFalse(DriveTls.mayUpgrade(failure, false, false, true));
        assertFalse(DriveTls.mayUpgrade(failure, false, true, false));
    }

    @Test public void handshakeRequiresOurLeafAndWorkingServerKey() throws Exception {
        tls = fixture();
        DriveTls.check(tls.getServerSocketFactory(), leaf);
        SSLContext missingKey = SSLContext.getInstance("TLS");
        missingKey.init(new KeyManager[0], null, null);
        Exception failure = assertThrows(Exception.class,
                () -> DriveTls.check(missingKey.getServerSocketFactory(), leaf));
        assertTrue(DriveTls.mayUpgrade(failure, false, true, true));
        X509Certificate original = leaf;
        assertTrue(new File(folder.getRoot(), "tls.p12").delete());
        fixture();
        assertNotEquals(original, leaf);
        assertThrows(Exception.class, () -> DriveTls.check(tls.getServerSocketFactory(), leaf));
    }

    @Test public void failedProbeDoesNotConsumePinOrStopThePort() throws Exception {
        tls = fixture();
        DrivePairing access = new DrivePairing("", ignored -> true);
        access.start(0);
        String pin = access.pin(1);
        CopyOnWriteArrayList<DriveStage> recorded = new CopyOnWriteArrayList<>();
        CountDownLatch incomplete = new CountDownLatch(1);
        LanHttpServer server = new LanHttpServer(0,
                (r,out) -> DriveHost.dispatch(r,out,access,null,()->5,null,recorded::add),
                tls.getServerSocketFactory(), stage -> {
                    recorded.add(stage);
                    if (stage == DriveStage.TLS_INCOMPLETE) incomplete.countDown();
                });
        int port = server.port();
        try (server) {
            assertTrue(server.serving());
            assertThrows(IOException.class, () -> new LanHttpServer(port,
                    (r,out) -> {}, tls.getServerSocketFactory()));
            // Like an unconfirmed iPhone probe, this client does not trust the leaf.
            SSLContext probe = SSLContext.getInstance("TLS");
            probe.init(null, null, null);
            try (SSLSocket socket = (SSLSocket) probe.getSocketFactory().createSocket("127.0.0.1",port)) {
                socket.setEnabledProtocols(new String[]{"TLSv1.2"});
                socket.setSoTimeout(5000);
                assertThrows(SSLException.class, socket::startHandshake);
            }
            assertTrue(incomplete.await(5, TimeUnit.SECONDS));
            assertTrue(server.serving());
            assertEquals(pin, access.pin(3));
            assertFalse(recorded.contains(DriveStage.PAIR_REQUEST));
            request(port, "GET /v1/hello", DRIVE, "", 200);
            request(port, "POST /v1/pair", DRIVE, "{}", 400);
            request(port, "POST /v1/pair", DRIVE, new JSONObject().put("pin", "wrong").toString(), 401);
            request(port, "POST /v1/pair", DRIVE, new JSONObject().put("pin", pin).toString(), 200);
            assertEquals("", access.pin(6));
            for (DriveStage event : new DriveStage[]{DriveStage.ACCEPTED, DriveStage.TLS_READY,
                    DriveStage.HELLO, DriveStage.PAIR_REQUEST, DriveStage.PAIR_INVALID,
                    DriveStage.PAIR_DENIED, DriveStage.PAIR_SAVED, DriveStage.PAIR_REPLY_SENT})
                assertTrue(event.name(), recorded.contains(event));
        }
        assertFalse(server.serving());
        try (LanHttpServer reopened = new LanHttpServer(port, (r,out) ->
                LanHttpServer.respond(out,200,"application/json","{}"), tls.getServerSocketFactory())) {
            request(reopened.port(), "GET /v1/hello", DRIVE, "", 200);
        }
    }

    @Test public void pinnedRouteSeparatesFilesAndBackupsAndRevokesBoth() throws Exception {
        tls = fixture();
        AtomicReference<String> files = new AtomicReference<>("");
        AtomicReference<String> backups = new AtomicReference<>("");
        DrivePairing p = new DrivePairing("","",(f,b) -> { files.set(f); backups.set(b); return true; });
        p.start(0);
        DriveStore store = new DriveStore(Collections::emptyList);
        try (LanHttpServer server = new LanHttpServer(0,
                (r,out) -> DriveHost.dispatch(r,out,p,store,()->5,
                    (q,sink) -> LanHttpServer.respond(sink,200,"application/json","{}")),tls.getServerSocketFactory())) {
            int port = server.port();
            JSONObject pair = new JSONObject(request(port,"POST /v1/pair",DRIVE,
                    new JSONObject().put("pin",p.pin(1)).toString(),200));
            String fileToken = pair.getString("token"), backupToken = pair.getString("backupToken");
            assertNotEquals(fileToken,backupToken);
            assertNotEquals(backupToken,backups.get());
            DrivePairing restarted=new DrivePairing(files.get(),backups.get(),(f,b)->true);
            assertTrue(restarted.backupAuthorized(backupToken)); assertFalse(restarted.authorized(backupToken));
            String auth = DRIVE+"Authorization: Bearer "+fileToken+"\r\n";
            String backupAuth = DRIVE+"Authorization: Bearer "+backupToken+"\r\n";
            request(port,"POST /v1/backup",DRIVE,"",401);
            request(port,"POST /v1/backup",auth,"",401);
            request(port,"POST /v1/backup-return",auth,"",401);
            request(port,"GET /v1/list",backupAuth,"",401);
            request(port,"POST /v1/unpair",backupAuth,"",401);
            request(port,"GET /v1/backup",backupAuth,"",400);
            request(port,"POST /v1/backup",backupAuth,"{}",200);
            request(port,"POST /v1/backup-return",backupAuth,"",200);
            request(port,"POST /v1/unpair",auth,"",200);
            request(port,"POST /v1/backup",backupAuth,"",401);
            assertEquals("",backups.get()); assertEquals("",files.get());
        }
    }
    @Test public void actualTlsPairBrowseUploadDownloadAndRevoke() throws Exception {
        tls = fixture();
        File volume = folder.newFolder("card");
        DriveStore store = new DriveStore(() -> Collections.singletonList(new DriveStore.Volume("usb:one","USB",volume,true)));
        DrivePairing p = new DrivePairing("", h -> true);
        p.start(0);
        try (LanHttpServer server = new LanHttpServer(0,
                (r,out) -> DriveHost.dispatch(r,out,p,store,()->5),tls.getServerSocketFactory())) {
            int port = server.port();
            request(port, "GET /v1/list", DRIVE, "",401);
            request(port, "GET /v1/list", "X-Natro-Client: 1\r\n", "",403);
            request(port, "GET /v1/list", DRIVE+"Origin: https://127.0.0.1:"+port+"\r\n","",403);
            request(port, "GET /api/files", DRIVE,"",403);
            request(port, "GET /v1/list?arg=1", DRIVE, "",403);
            String pin = new JSONObject().put("pin",p.pin(1)).toString();
            String token = new JSONObject(request(port,"POST /v1/pair", DRIVE,pin,200)).getString("token");
            request(port,"POST /v1/pair",DRIVE,pin,401);
            String auth = DRIVE+"Authorization: Bearer "+token+"\r\n";
            String json = request(port, "GET /v1/list", auth+"X-Natro-Id: root\r\n","",200);
            String root = new JSONObject(json).getJSONArray("items").getJSONObject(0).getString("id");
            String name = Base64.getUrlEncoder().withoutPadding().encodeToString("Лето.txt".getBytes(UTF_8));
            String contents = "Строка\n🌲";
            String fields = auth+"X-Natro-Parent: "+root+"\r\nX-Natro-Name: "+name+"\r\nX-Natro-Folder: 0\r\n";
            JSONObject file = new JSONObject(request(port,"POST /v1/create",fields,contents,200));
            assertEquals("Лето.txt",file.getString("name"));
            String item = auth+"X-Natro-Id: "+file.getString("id")+"\r\nX-Natro-Version: "+file.getString("version")+"\r\n";
            assertEquals(contents,request(port,"GET /v1/read",item,"",200));
            request(port,"POST /v1/create",fields,contents,409);
            request(port,"POST /v1/unpair",auth,"",200);
            request(port,"GET /v1/read",item,"",401);
        }
    }
}
