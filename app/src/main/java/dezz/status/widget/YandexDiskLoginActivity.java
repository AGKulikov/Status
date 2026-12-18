/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import dezz.status.widget.files.*;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsStyle;
import java.util.concurrent.*;

/** Credentials, QR and second-factor challenges stay on the real Yandex Passport page. */
public final class YandexDiskLoginActivity extends AppCompatActivity {
    private static final String START_URL="https://passport.yandex.ru/auth?retpath=https%3A%2F%2Fdisk.yandex.ru%2Fclient%2Fdisk";
    private WebView web;
    private TextView status;
    private boolean checking;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    public static boolean allowed(String value) {
        try {Uri uri=Uri.parse(value);String host=uri.getHost();
            return "https".equals(uri.getScheme())&&host!=null&&(host.equals("yandex.ru")||host.endsWith(".yandex.ru"))
                    &&uri.getUserInfo()==null&&(uri.getPort()==-1||uri.getPort()==443);
        }catch(Exception ignored){return false;}
    }
    @Override protected void onCreate(Bundle state) {
        dezz.status.widget.settings.SettingsAppearance.configure(this);
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar=new LinearLayout(this);
        int gap=SettingsStyle.dp(this,12);
        bar.setPadding(gap,gap/2,gap,gap/2);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout info=new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView origin=new TextView(this);
        origin.setText("https://passport.yandex.ru");
        info.addView(origin);
        status=new TextView(this);
        status.setVisibility(View.GONE);
        info.addView(status);
        bar.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        Button done=new Button(this);
        done.setText("Проверить вход");
        done.setOnClickListener(v->checkSession());
        bar.addView(done);
        Button retry=new Button(this);
        retry.setText("Повторить");
        // Restart at the trusted entry point without replaying form submissions.
        retry.setOnClickListener(v->web.loadUrl(START_URL));
        retry.setVisibility(View.GONE);
        bar.addView(retry);
        root.addView(bar);
        web=new WebView(this);
        SettingsStyle.keepTree(web);
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        Button cancel=new Button(this);
        cancel.setText("Отмена");
        cancel.setOnClickListener(v->{setResult(RESULT_CANCELED);finish();});
        SettingsBackNavigation.install(this, root, "Вход в Яндекс Диск", this::finish,cancel);
        dezz.status.widget.settings.SettingsAppearance.attach(this);
        WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSaveFormData(false);settings.setSupportMultipleWindows(false);
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request) {
                if(!allowed(request.getUrl().toString())){notice("Этот переход не относится к входу Яндекса");return true;}return false;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return !allowed(url);}
            @Override public void onPageStarted(WebView view,String url,Bitmap icon){
                origin.setText(allowed(url)?"https://"+Uri.parse(url).getHost():"");
                retry.setVisibility(View.GONE);
                done.setVisibility(View.VISIBLE);
                status.setVisibility(View.GONE);
            }
            private void failed(WebResourceRequest request){
                if(!request.isForMainFrame())return;
                notice("Не удалось загрузить страницу Яндекса. Проверьте подключение к интернету.");
                done.setVisibility(View.GONE);
                retry.setVisibility(View.VISIBLE);
            }
            @Override public void onReceivedError(WebView view,WebResourceRequest request,WebResourceError error){
                failed(request);
            }
            @Override public void onReceivedHttpError(WebView view,WebResourceRequest request,WebResourceResponse response){
                failed(request);
            }
            @Override public void onPageFinished(WebView view,String url) {
                Uri uri=Uri.parse(url);
                if(retry.getVisibility()!=View.VISIBLE&&allowed(url)&&"disk.yandex.ru".equals(uri.getHost())&&uri.getPath()!=null&&uri.getPath().startsWith("/client"))checkSession();
            }
            // Default SSL handling cancels failures. No JS bridge, password interception or TLS bypass.
        });
        web.loadUrl(START_URL);
    }
    private void notice(String text) {
        status.setText(text);
        status.setVisibility(View.VISIBLE);
    }
    private void checkSession() {
        if(checking)return;
        String cookies=CookieManager.getInstance().getCookie("https://disk.yandex.ru/");
        if(cookies==null){notice("Сначала завершите вход на странице Яндекса");return;}
        checking=true;notice("Проверка доступа к Диску…");
        android.content.Context app=getApplicationContext();
        worker.execute(()->{
            try {
                YandexDiskSession session=YandexDiskSession.get(app);session.importWebSession(cookies);
                new YandexFiles(session,null).list("/");
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){setResult(RESULT_OK);finish();}});
            } catch(Exception failure) {
                runOnUiThread(()->{checking=false;if(!isDestroyed())notice(FileTaskService.safeMessage(failure));});
            }
        });
    }
    /** Expire only Yandex cookies, leaving other embedded web sessions alone. */
    public static void clearWebSession() {
        CookieManager manager=CookieManager.getInstance();
        for(String host:new String[]{"disk.yandex.ru","passport.yandex.ru","yandex.ru"}) {
            String header=manager.getCookie("https://"+host+"/");if(header==null)continue;
            for(String item:header.split(";")) {
                int equals=item.indexOf('=');if(equals<1)continue;String name=item.substring(0,equals).trim();
                for(String domain:new String[]{host,".yandex.ru"})for(String path:new String[]{"/","/client","/auth"})
                    manager.setCookie("https://"+host+"/",name+"=; Max-Age=0; Path="+path+"; Domain="+domain+"; Secure");
            }
        }
        manager.flush();
    }
    @Override protected void onDestroy(){worker.shutdownNow();if(web!=null){web.stopLoading();web.destroy();}super.onDestroy();}
}
