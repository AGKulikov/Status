/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import android.app.Application;
import android.content.Context;
import android.provider.Settings;
import dezz.status.widget.backup.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class HelperBackupRouteTest {
    @Test public void serviceModeDrainsAbandonedStagingWithoutRevokingHelper() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        LanTrustStore trust = new LanTrustStore(app);
        DrivePairing pair = new DrivePairing("", "", trust::setDriveGrants);
        pair.start(0);
        DrivePairing.Credentials issued = pair.pairWithBackup(pair.pin(1), 2);
        File work = new File(app.getCacheDir(), "helper-daily/snapshot");
        BackupFiles.directory(work);
        BackupFiles.atomicWrite(new File(work, "partial"), new byte[]{1,2,3});
        pair.stop();
        assertFalse(pair.backupAuthorized(issued.backupToken));
        assertTrue(HelperBackupRoute.drain(app, 100));
        assertFalse(work.exists());
        assertTrue(HelperBackupRoute.drain(app, 100));
        DrivePairing restored = new DrivePairing(trust.driveHash(), trust.backupHash(), trust::setDriveGrants);
        assertTrue(restored.backupAuthorized(issued.backupToken));
        assertTrue(restored.authorized(issued.token));
    }

    @Test public void unicodeAndDateAgreeWithHelper() throws Exception {
        String secret="1234567🚙";
        assertArrayEquals(secret.toCharArray(),HelperBackupRoute.password(encode(secret)));
        for (String s : Arrays.asList("短", "123456🚙",String.join("",Collections.nCopies(44,"雪"))))
            assertThrows(IOException.class,()->HelperBackupRoute.password(encode(s)));
        assertThrows(IOException.class,()->HelperBackupRoute.password("//////////8="));
        assertEquals("2028-02-29",HelperBackupExport.validateDay("2028-02-29"));
        assertThrows(IOException.class,()->HelperBackupExport.validateDay("2026-02-29"));
    }
    private String encode(String s) { return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    @Test public void realResponseCanBeDecryptedAndTruncationNeverEnqueuesRestore() throws Exception {
        Context app=RuntimeEnvironment.getApplication();
        Settings.Secure.putString(app.getContentResolver(),"android_id","device");
        LanTrustStore trust=new LanTrustStore(app);
        DrivePairing pair=new DrivePairing("","",trust::setDriveGrants);
        pair.start(0);
        DrivePairing.Credentials c=pair.pairWithBackup(pair.pin(1),2);
        assertTrue(new DrivePairing(trust.driveHash(),trust.backupHash(),trust::setDriveGrants).backupAuthorized(c.backupToken));
        HelperBackupRoute route=new HelperBackupRoute(app,pair);
        Map<String,String> headers=new HashMap<>();
        headers.put("authorization","Bearer "+c.backupToken);
        String key="Тест-пароль🚙";
        byte[] body=new JSONObject().put("day","2026-12-18").put("password",encode(key)).toString().getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        LanHttpServer.Request r=new LanHttpServer.Request("POST","/v1/backup","host",headers,body.length,new ByteArrayInputStream(body));
        FutureTask<Void> task=new FutureTask<>(()->{route.handle(r,out); return null;});
        new Thread(task).start();task.get(60,TimeUnit.SECONDS);
        byte[] bytes=out.toByteArray();
        String result=new String(bytes,StandardCharsets.ISO_8859_1);
        int start=result.indexOf("\r\n\r\n")+4;
        String response=result.substring(0,start);
        assertTrue(response,response.startsWith("HTTP/1.1 200 "));
        byte[] file=Arrays.copyOfRange(bytes,start,bytes.length);
        assertTrue(response.contains("Content-Length: "+file.length+"\r\n"));
        String sha=DrivePairing.digest(file);
        assertTrue(response.contains("X-Natro-SHA256: "+sha+"\r\n"));
        assertFalse(response.contains(encode(key)));
        JSONObject meta=BackupArchive.read(new ByteArrayInputStream(file),key.toCharArray(),new File(app.getCacheDir(),"restore"));
        assertEquals("2026-12-18",meta.getString("helperDay"));
        headers.put("x-natro-password",encode(key));
        headers.put("x-natro-sha256",sha);
        NavigatorBackupProvider provider=new NavigatorBackupProvider();
        android.content.pm.ProviderInfo info=new android.content.pm.ProviderInfo();
        info.authority=app.getPackageName()+".backup.navigator";
        provider.attachInfo(app,info);
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(info.authority,provider);
        out.reset();
        route.handle(new LanHttpServer.Request("POST","/v1/backup-return","host",headers,file.length,new ByteArrayInputStream(file)),out);
        assertTrue(out.toString("UTF-8").startsWith("HTTP/1.1 200 "));
        try(HelperBackupInbox.Pending incoming=HelperBackupInbox.take()){
            assertArrayEquals(key.toCharArray(),incoming.password());
            assertEquals(sha,BackupFiles.sha256(new File(incoming.verifiedUri().getPath())));
        }
        out.reset();
        route.handle(new LanHttpServer.Request("POST","/v1/backup-return","host",headers,file.length,new ByteArrayInputStream(file)),out);
        assertTrue(out.toString("UTF-8").startsWith("HTTP/1.1 200 "));
        HelperBackupInbox.clearPending();
        assertThrows(IOException.class,HelperBackupInbox::take);
        file[100]^=1;
        out.reset();
        route.handle(new LanHttpServer.Request("POST","/v1/backup-return","host",headers,file.length,new ByteArrayInputStream(file)),out);
        assertTrue(out.toString("UTF-8").startsWith("HTTP/1.1 400 "));
        assertThrows(IOException.class,HelperBackupInbox::take);
        assertTrue(pair.revoke());
        assertEquals("",trust.backupHash());
    }
}
