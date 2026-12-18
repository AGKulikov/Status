/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import dezz.status.widget.files.*;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsStyle;
import java.util.concurrent.*;

/** Native login and optional web login, as in the reference app. No credentials in saved state. */
public final class YandexDiskConnectActivity extends AppCompatActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private YandexPassport passport;
    private EditText login,password,code;
    private TextView detail,status;
    private Button enter,webButton;
    private boolean challenge;
    @Override protected void onCreate(Bundle state){
        dezz.status.widget.settings.SettingsAppearance.configure(this);
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);int spacing=SettingsStyle.dp(this,20);root.setPadding(spacing,spacing,spacing,spacing);scroll.addView(root);
        detail=new TextView(this);detail.setText("Введите логин и пароль. Пароль не сохраняется.");detail.setTextSize(18);root.addView(detail);
        login=field(root,"Логин или почта",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password=field(root,"Пароль",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        code=field(root,"Код из письма",InputType.TYPE_CLASS_TEXT);code.setVisibility(View.GONE);
        status=new TextView(this);status.setTextSize(18);root.addView(status);
        enter=button(root,"Войти с паролем",this::submit);
        SettingsStyle.button(enter,true);
        TextView alternative=new TextView(this);
        alternative.setPadding(0,spacing,0,spacing/2);
        alternative.setText("Для входа по QR-коду, через Яндекс Ключ или другим способом откройте страницу Яндекса.");
        root.addView(alternative);
        webButton=button(root,"Войти на странице Яндекса",()->startActivityForResult(new Intent(this,YandexDiskLoginActivity.class),1));
        setContentView(scroll);
        SettingsBackNavigation.install(this, scroll, "Подключить Яндекс Диск", this::finish);
        dezz.status.widget.settings.SettingsAppearance.attach(this);
    }
    private EditText field(LinearLayout root,String hint,int type){EditText field=new EditText(this);field.setHint(hint);field.setTextSize(20);field.setSingleLine();field.setInputType(type);field.setSaveEnabled(false);field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);root.addView(field,new LinearLayout.LayoutParams(-1,(int)(64*getResources().getDisplayMetrics().density)));return field;}
    private Button button(LinearLayout root,String text,Runnable action){Button button=new Button(this);button.setAllCaps(false);button.setText(text);button.setTextSize(18);button.setOnClickListener(v->action.run());root.addView(button);return button;}
    private void submit(){
        String user=login.getText().toString().trim(),secret=password.getText().toString(),answer=code.getText().toString().trim();
        if((!challenge&&(user.isEmpty()||secret.isEmpty()))||(challenge&&answer.isEmpty())){status.setText("Заполните поля входа");return;}
        password.setText("");code.setText("");enter.setEnabled(false);webButton.setEnabled(false);status.setText("Подключение к Яндексу…");
        android.content.Context app=getApplicationContext();
        worker.execute(()->{try{
            boolean done;if(challenge){passport.confirm(answer);done=true;}else{passport=new YandexPassport();done=passport.login(user,secret);}
            if(done){YandexDiskSession session=YandexDiskSession.get(app);session.replace(passport.cookies());new YandexFiles(session,null).list("/");runOnUiThread(()->{if(!isDestroyed()){setResult(RESULT_OK);finish();}});}
            else runOnUiThread(()->{if(isDestroyed())return;challenge=true;detail.setVisibility(View.GONE);login.setVisibility(View.GONE);password.setVisibility(View.GONE);code.setVisibility(View.VISIBLE);status.setText("Введите код из письма: "+passport.hint);enter.setText("Подтвердить код");enter.setEnabled(true);webButton.setEnabled(true);});
        }catch(Exception failure){runOnUiThread(()->{if(!isDestroyed()){status.setText(FileTaskService.safeMessage(failure));enter.setEnabled(true);webButton.setEnabled(true);}});}});
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==1&&result==RESULT_OK){setResult(RESULT_OK);finish();}}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
