/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;
import android.os.Bundle;
import android.widget.*;
import dezz.status.widget.adb.*;
import dezz.status.widget.settings.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
public final class HudLcaPatchActivity extends SettingsActivity {
    private AdbConsoleSession session;private TextView status;
    private final List<Button> operationButtons=new ArrayList<>();
    private final List<Button> patchButtons=new ArrayList<>();
    private boolean moduleVerified;
    private static final java.util.concurrent.atomic.AtomicLong OPERATION_SEQUENCE = new java.util.concurrent.atomic.AtomicLong();
    private volatile String operationId = "none", shellDiagnostics = "shell_stage=unobserved";
    private long submittedAt;
    @Override protected boolean usesEditorSections(){return false;}
    private void heading(LinearLayout page,String name) {
        TextView label=new TextView(this);
        label.setText(name);
        label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        label.setAccessibilityHeading(true);
        label.setPadding(0,SettingsStyle.dp(this,16),0,SettingsStyle.dp(this,8));
        page.addView(label);
    }
    @Override protected void onCreate(Bundle state){super.onCreate(state);session=new AdbConsoleSession(this);setTitle("HUD/LCA");
        ScrollView scroll=new ScrollView(this);LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(24,20,24,24);scroll.addView(page);
        heading(page,"Совместимость и оригинал");
        status=new TextView(this);
        status.setText("Модуль и наличие резервного оригинала ещё не проверены.");
        status.setTextIsSelectable(true);
        page.addView(status);
        SettingsStyle.button(add(page,"Проверить модуль",()->execute(null)),true);
        TextView hint=new TextView(this);hint.setText("Только известный модуль Android 9 / ARM64. Проверка сверяет размер, SHA-256 и исходный блок. Запись требует root и доступного remount. Оригинал хранится вне Natro и рядом с модулем. Применяйте на стоящем автомобиле. Физический эффект зависит от прошивки.");page.addView(hint);
        heading(page,"Восстановление и варианты модуля");
        for(HudLcaPatch.Mode mode:HudLcaPatch.Mode.values())patchButtons.add(add(page,mode==HudLcaPatch.Mode.ORIGINAL?"Восстановить оригинал":"Применить "+mode.label,()->new SettingsDialogBuilder(this).plainContent().setTitle(mode.label).setMessage("Проверить совместимость, сохранить оригинал и заменить системный модуль? При разрыве связи не повторяйте операцию автоматически: сначала проверьте установленный файл.").setNegativeButton("Отмена",null).setPositiveButton(mode==HudLcaPatch.Mode.ORIGINAL?"Восстановить":"Применить",(d,w)->execute(mode)).show()));
        heading(page,"Перезагрузка");
        add(page,"Перезагрузить головное устройство",()->new SettingsDialogBuilder(this).plainContent().setTitle("Перезагрузить ГУ?").setMessage("Перезагрузка выполняется отдельно от установки патча.").setNegativeButton("Отмена",null).setPositiveButton("Перезагрузить",(d,w)->submit("Перезагрузка",s->{s.connect();AdbShellResult.Result result=s.command("reboot");if(!result.success()||result.truncated)throw new IOException(result.describe());},"Запрос перезагрузки отправлен; завершение проверяется на ГУ.")).show());
        setContentView(scroll);SettingsBackNavigation.install(this,scroll);setOperationBusy(false);
    }
    private Button add(LinearLayout page,String text,Runnable action){Button button=new Button(this);button.setText(text);button.setAllCaps(false);page.addView(button);operationButtons.add(button);button.setOnClickListener(v->{if(!session.busy())action.run();else Toast.makeText(this,"Дождитесь завершения текущей операции",Toast.LENGTH_SHORT).show();});return button;}
    private void execute(HudLcaPatch.Mode mode){
        if(session.busy())return;
        if(mode!=null&&!moduleVerified){status.setText("Совместимость модуля не подтверждена. Доступна только проверка.");return;}
        moduleVerified=false;submit(mode==null?"Проверка модуля":"Применение "+mode.label,s->{
        s.stage("connect");s.connect();dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync("hud-lca","stage=connected operation="+(mode==null?"inspect":mode.name()));
        if(mode!=null){s.daemonRoot(true);dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync("hud-lca","stage=root_identity_confirmed");}
        s.stage(mode==null?"inspect_shell":"install_shell");
        HudLcaDiagnostics trace=new HudLcaDiagnostics(event->dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync(
                "hud-lca","operation_id="+operationId+", elapsed_ms="+(android.os.SystemClock.elapsedRealtime()-submittedAt)+", "+event));
        AdbShellResult.Result result;
        try { result=s.command(mode==null?HudLcaPatch.inspect():HudLcaPatch.install(mode),trace::accept); }
        finally { shellDiagnostics=trace.summary(); }
        dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync("hud-lca","stage=shell_result operation="+(mode==null?"inspect":mode.name())
                +", operation_id="+operationId+", exit="+result.exitCode+", truncated="+result.truncated
                +", inspected_mode="+HudLcaPatch.inspectedMode(result.output)+", "+shellDiagnostics);
        // Keep failed command output too; otherwise last-report still describes an older success.
        IOException reportFailure=null;
        try {
            File record=new File(getFilesDir(),"hud-lca-patch/last-report.txt");
            dezz.status.widget.backup.BackupFiles.atomicWrite(record,result.output.getBytes(StandardCharsets.UTF_8));
        } catch(IOException failure) {
            reportFailure=failure;
            dezz.status.widget.diagnostics.DiagnosticJournal.operationFailure("hud-lca",
                    "stage=report_persist_failed, operation_id="+operationId+", error="+failure.getClass().getSimpleName());
        }
        if(!result.success()||result.truncated)throw new IOException(result.describe());
        if(mode==null&&HudLcaPatch.inspectedMode(result.output)==null)throw new IOException("Нет подтверждения полной проверки модуля\n"+result.describe());
        if(mode!=null&&!result.output.contains("NATRO_HUD_PATCH_VERIFIED_"+mode.name()))throw new IOException("Нет подтверждения финального чтения");
        if(reportFailure!=null)throw new IOException("Результат shell получен, но локальный отчёт не сохранён",reportFailure);
        runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()){moduleVerified=true;status.setText(result.output+(mode==null?"\nПроверка файла завершена. Root и remount для записи этой проверкой не подтверждены.":"\nФайл проверен. Перезагрузка — отдельной кнопкой."));}});
    },null);}
    private void setOperationBusy(boolean busy){for(Button button:operationButtons)button.setEnabled(!busy&&(!patchButtons.contains(button)||moduleVerified));}
    static String failureMessage(String operation,Exception error){
        String detail=error.getMessage();if(detail==null||detail.trim().isEmpty())detail=error.getClass().getSimpleName();
        String next="Проверка модуля".equals(operation)
                ?"Проверка не завершена; установка не выполнялась. Причина указана выше. Если соединение ADB недоступно, проверьте его и разрешение RSA в разделе ADB."
                :"Результат операции не подтверждён. Автоматического повтора нет. Перед повторным применением проверьте установленный файл; не считайте его прежним или изменённым без чтения.";
        return operation+": ошибка\n"+detail+"\n\n"+next+"\nКаталог резервного оригинала (наличие не подтверждено): "+HudLcaPatch.BACKUP;
    }
    private void submit(String name,AdbConsoleSession.Operation operation,String completed){
        if(session.busy()){Toast.makeText(this,"Дождитесь завершения текущей операции",Toast.LENGTH_SHORT).show();return;}
        CharSequence previous=status.getText();status.setText(name+"…\nОперация выполняется один раз; ожидание — до 60 секунд.");setOperationBusy(true);
        operationId="lca-"+OPERATION_SEQUENCE.incrementAndGet();
        submittedAt=android.os.SystemClock.elapsedRealtime();shellDiagnostics="shell_stage=unobserved";
        dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync("hud-lca","stage=submitted operation="+name+", operation_id="+operationId);
        boolean accepted=session.submit(operation,error->{
            String resultRecord = "stage=completed operation="+name
                    +", result="+(error==null?"success":"failed")+", reason="+(error==null?"none":error.getClass().getSimpleName())
                    +", operation_stage="+session.stage().replace('_',' ')+", root_probe="+session.rootProbeSummary()
                    +", operation_id="+operationId+", elapsed_ms="+(android.os.SystemClock.elapsedRealtime()-submittedAt)+", "+shellDiagnostics
                    +", cause="+(error==null||error.getCause()==null?"none":error.getCause().getClass().getSimpleName());
            dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync("hud-lca",resultRecord);
            if(error!=null)dezz.status.widget.diagnostics.DiagnosticJournal.operationFailure("hud-lca",resultRecord);
            runOnUiThread(()->{
            if(isDestroyed()||isFinishing())return;
            if(error!=null){moduleVerified=false;status.setText(failureMessage(name,error));}else if(completed!=null)status.setText(completed);
            setOperationBusy(false);
        });});
        if(!accepted){setOperationBusy(false);status.setText(previous);Toast.makeText(this,"Операция не запущена: сеанс занят или закрыт",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onDestroy(){if(session!=null)session.close();super.onDestroy();}
}
