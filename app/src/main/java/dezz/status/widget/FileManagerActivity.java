/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.Manifest;
import androidx.appcompat.app.AlertDialog;
import dezz.status.widget.settings.SettingsDialogBuilder;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.text.*;
import android.text.format.Formatter;
import android.view.*;
import android.webkit.MimeTypeMap;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import dezz.status.widget.backup.BackupPreferences;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsDestinationCatalog;
import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.files.*;
import dezz.status.widget.transfer.LanFileStore;
import java.io.*;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.*;

/** Native two-pane manager; its workers never share the boot/media/Bluetooth executors. */
public final class FileManagerActivity extends AppCompatActivity {
    private static final int STORAGE=8340,TREE=8341,LOGIN=8342;
    private int pageColor, cardSurface, accent, ink, muted, menuTextSp;
    private final ExecutorService reads=Executors.newFixedThreadPool(2);
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Pane[] panes=new Pane[2];
    private int active,treePane,sort;
    private boolean compact,showHidden,resumed;
    private SharedPreferences settings;
    private TextView operation;
    private HorizontalScrollView selectionBar;
    private Button renameAction, cutAction, deleteAction, openAction, shareAction;
    private int loginPane;
    private FileLocation loginTarget;
    private RecentFilesDialog recent;
    private int localOpenRequest;
    private FileLocation clipboardSource;
    private List<FileEntry> clipboard=new ArrayList<>();
    private boolean cut;
    private long seenRevision=-1;
    private long seenIncoming = LanFileStore.receivedRevision();
    private static final String OPEN_INBOX = "open_natro_inbox";
    private final Runnable poll=new Runnable(){@Override public void run(){
        if(isDestroyed())return;
        operation.setText(FileTaskService.status+(FileTaskService.busy?" · нажмите, чтобы отменить":""));
        if(seenRevision!=FileTaskService.revision){seenRevision=FileTaskService.revision;if(!FileTaskService.busy){reloadBoth();if(recent!=null && recent.showing())recent.refresh();}}
        long incoming = LanFileStore.receivedRevision();
        if (incoming != seenIncoming) {
            seenIncoming = incoming;
            for (Pane p : panes) if ("incoming".equals(p.location.kind)
                    || ("local".equals(p.location.kind) && p.location.path.endsWith("/" + LanFileStore.INBOX)))
                load(p);
            if (recent != null && recent.showing()) recent.refreshIncoming();
        }
        main.postDelayed(this,500);
    }};
    private final class Pane {
        final int index;
        FileLocation location;
        LinearLayout box;
        Button place, paste;
        TextView path,summary;
        EditText filter;
        ListView list;
        List<FileEntry> entries=new ArrayList<>(),visible=new ArrayList<>();
        Set<String> selected=new LinkedHashSet<>();
        Future<?> loading;
        long generation;
        boolean searchResults;
        Pane(int index,FileLocation location){this.index=index;this.location=location;}
    }
    public static void launch(Context context){context.startActivity(new Intent(context,FileManagerActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
    public static void openInbox(Context context) {
        context.startActivity(new Intent(context, FileManagerActivity.class).putExtra(OPEN_INBOX, true));
    }
    private void showInbox() {
        try {setLocation(current(), FileLocation.incoming());}
        catch (IOException unavailable) {error(unavailable);}
    }
    private int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private GradientDrawable background(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));return d;}
    private TextView text(String label,float size,int color){TextView view=new TextView(this);view.setText(label);view.setTextSize(size <= 12 ? size : Math.max(size, size > 16 ? menuTextSp : menuTextSp - 3));view.setTextColor(color);return view;}
    private Button button(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        SettingsStyle.button(button, false);
        button.setOnClickListener(v -> action.run());
        return button;
    }
    @Override protected void onCreate(Bundle state) {
        dezz.status.widget.settings.SettingsAppearance.configure(this);
        super.onCreate(state);
        SettingsDestinationCatalog.Destination destination = SettingsDestinationCatalog.forActivity(getClass().getName());
        String title = destination == null ? "Файлы и накопители" : destination.title;
        setTitle(title);
        pageColor = SettingsStyle.background(this);
        cardSurface = SettingsStyle.surface(this);
        accent = SettingsStyle.accent(this);
        ink = SettingsStyle.ink(this);
        muted = SettingsStyle.muted(this);
        menuTextSp = SettingsStyle.textSp(this);
        settings=BackupPreferences.open(this,"natro_file_manager_v1",0);
        showHidden=settings.getBoolean("showHidden",false);sort=settings.getInt("sort",0);
        compact=getResources().getConfiguration().screenWidthDp<900;
        try {
            FileLocation root=new FileLocation("local",Environment.getExternalStorageDirectory().getAbsolutePath(),"/","Устройство");
            for(int i=0;i<2;i++) {
                FileLocation location=root;
                String encoded=state==null?settings.getString("pane"+i,""):state.getString("pane"+i,"");
                if(!encoded.isEmpty())try{location=FileLocation.decode(encoded);}catch(Exception ignored){}
                panes[i]=new Pane(i,location);
            }
            if(state!=null)active=state.getInt("active",0)==1?1:0;
        }catch(Exception impossible){finish();return;}
        if (state != null) {
            treePane = state.getInt("treePane", 0) == 1 ? 1 : 0;
            loginPane = state.getInt("loginPane", 0) == 1 ? 1 : 0;
            try {
                if (state.containsKey("loginTarget")) loginTarget = FileLocation.decode(state.getString("loginTarget"));
            } catch (Exception ignored) { loginTarget = null; }
        }
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(pageColor);root.setPadding(dp(18),dp(8),dp(18),dp(10));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(button("Недавние", this::showRecent));
        header.addView(button(PhoneFiles.LABEL, this::showInbox));
        if (compact) header.addView(button("Другая панель", () -> activate(1-active)));
        header.addView(button("Ещё",this::more));
        selectionBar = new HorizontalScrollView(this);
        selectionBar.setScrollbarFadingEnabled(false);
        LinearLayout tools = new LinearLayout(this);
        tools.addView(button("Копировать", () -> copySelection(false)));
        tools.addView(cutAction=button("Вырезать", () -> copySelection(true)));
        tools.addView(renameAction=button("Переименовать", this::rename));
        tools.addView(openAction=button("Открыть", () -> openSelected(false)));
        tools.addView(shareAction=button("Поделиться", () -> openSelected(true)));
        tools.addView(button("Свойства", this::properties));
        tools.addView(button("ZIP",this::archives));
        tools.addView(deleteAction=button("Удалить", this::delete));
        tools.addView(button("Снять выбор", () -> {current().selected.clear();render(current());}));
        selectionBar.addView(tools);
        root.addView(selectionBar);
        LinearLayout columns=new LinearLayout(this);
        for(Pane pane:panes) {buildPane(pane);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(4),dp(8),dp(4),dp(6));columns.addView(pane.box,lp);}
        root.addView(columns,new LinearLayout.LayoutParams(-1,0,1));
        operation=text("Готово к работе",15,muted);operation.setMinHeight(dp(36));operation.setGravity(Gravity.CENTER_VERTICAL);operation.setOnClickListener(v->{if(FileTaskService.busy)new SettingsDialogBuilder(this).plainContent().setTitle("Отменить текущую операцию?").setMessage("Уже завершённые файлы останутся в назначении.").setNegativeButton("Продолжить",null).setPositiveButton("Отменить",(d,w)->FileTaskService.cancel()).show();});root.addView(operation);
        setContentView(root);
        HorizontalScrollView fileActions = new HorizontalScrollView(this);
        fileActions.addView(header);
        if (compact) root.addView(fileActions, 0);
        SettingsBackNavigation.install(this, root, title, this::finish, compact ? null : fileActions);
        getWindow().setStatusBarColor(pageColor);
        getWindow().setNavigationBarColor(pageColor);
        activate(active);
        if (state == null && getIntent().getBooleanExtra(OPEN_INBOX, false)) showInbox();
        if (state != null && state.getBoolean("showRecent")) showRecent();
        if(checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,Manifest.permission.WRITE_EXTERNAL_STORAGE},STORAGE);
    }
    private void showRecent() {
        if (recent != null && recent.showing()) return;
        recent = new RecentFilesDialog(this, settings, reads, showHidden, new RecentFilesDialog.Actions() {
            @Override public void open(RecentFiles.Entry entry, boolean share) {
                openLocal(entry.root, entry.file.path, share, entry.incoming ? entry.file.name : null);
            }
            @Override public void showFolder(RecentFiles.Entry entry) {
                try {
                    Pane pane = current();
                    if (entry.incoming) {
                        String path = FileLocation.phoneFiles(FileManagerActivity.this).path(entry.root, entry.file.path);
                        setLocation(pane, FileLocation.incoming());
                        pane.selected.add(path);
                        return;
                    }
                    setLocation(pane, new FileLocation("local", entry.root.getPath(),
                            FilePaths.parent(entry.file.path), RecentFilesDialog.volumeLabel(entry.root)));
                    pane.selected.add(entry.file.path);
                } catch (Exception failure) { error(failure); }
            }
        });
        recent.show();
    }
    private void buildPane(Pane pane) {
        pane.box=new LinearLayout(this);pane.box.setOrientation(LinearLayout.VERTICAL);pane.box.setPadding(dp(12),dp(10),dp(12),dp(8));pane.box.setBackground(background(cardSurface));
        LinearLayout top=new LinearLayout(this);pane.place=button(pane.location.label+" ▾",()->{activate(pane.index);places(pane);});top.addView(pane.place,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(button("↑",()->{activate(pane.index);navigate(pane,FilePaths.parent(pane.location.path));}));top.addView(button("Обновить",()->load(pane)));pane.box.addView(top);
        pane.paste=button("Вставить сюда", () -> { activate(pane.index); paste(); });
        SettingsStyle.button(pane.paste, true);
        pane.paste.setVisibility(View.GONE);
        pane.box.addView(pane.paste, new LinearLayout.LayoutParams(-1,-2));
        pane.path=text(pane.location.path,16,accent);pane.path.setPadding(dp(5),dp(5),dp(5),dp(8));pane.path.setSingleLine();pane.path.setEllipsize(TextUtils.TruncateAt.MIDDLE);pane.path.setOnClickListener(v->input("Перейти в папку",pane.location.path,value->navigate(pane,FilePaths.normalize(value))));pane.box.addView(pane.path);
        LinearLayout find=new LinearLayout(this);pane.filter=new EditText(this);pane.filter.setTextColor(ink);pane.filter.setHintTextColor(muted);pane.filter.setSingleLine();pane.filter.setTextSize(menuTextSp);pane.filter.setHint("Фильтр по имени");
        dezz.status.widget.settings.SettingsAppearance.apply(this, pane.filter);
        find.addView(pane.filter,new LinearLayout.LayoutParams(0,-2,1));find.addView(button("Поиск",()->search(pane)));pane.box.addView(find);
        pane.filter.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){activate(pane.index);render(pane);}public void afterTextChanged(Editable e){}});
        pane.summary=text("Загрузка…",14,muted);pane.summary.setPadding(dp(5),dp(6),0,dp(6));pane.box.addView(pane.summary);
        pane.list=new ListView(this);pane.list.setDivider(null);pane.list.setChoiceMode(ListView.CHOICE_MODE_NONE);pane.box.addView(pane.list,new LinearLayout.LayoutParams(-1,0,1));
        pane.list.setOnItemClickListener((parent,view,position,id)->{
            activate(pane.index);FileEntry item=pane.visible.get(position);
            if(!pane.selected.isEmpty()){toggle(pane,item);return;}
            if(item.directory)navigate(pane,item.path);else openEntry(pane,item,false);
        });
        pane.list.setOnItemLongClickListener((parent,view,position,id)->{LongPressFeedback.play(view);activate(pane.index);toggle(pane,pane.visible.get(position));return true;});
    }
    private Pane current(){return panes[active];}
    private void activate(int index){active=index;for(Pane pane:panes)if(pane!=null&&pane.box!=null){pane.box.setVisibility(compact&&pane.index!=active?View.GONE:View.VISIBLE);GradientDrawable bg=background(cardSurface);bg.setStroke(dp(pane.index==active?2:1),pane.index==active?accent:SettingsStyle.border(this));pane.box.setBackground(bg);} updateActions();}

    private static boolean writableLocation(FileLocation location) {
        return !"incoming".equals(location.kind) && !"public".equals(location.kind);
    }

    private void updateActions() {
        Pane source=current();
        boolean selected=!source.selected.isEmpty();
        selectionBar.setVisibility(selected?View.VISIBLE:View.GONE);
        boolean single=source.selected.size()==1;
        boolean file=single && source.entries.stream().anyMatch(e -> !e.directory && source.selected.contains(e.path));
        openAction.setVisibility(file?View.VISIBLE:View.GONE);
        shareAction.setVisibility(file?View.VISIBLE:View.GONE);
        cutAction.setVisibility(writableLocation(source.location)?View.VISIBLE:View.GONE);
        renameAction.setVisibility(single && writableLocation(source.location)?View.VISIBLE:View.GONE);
        deleteAction.setVisibility(writableLocation(source.location)?View.VISIBLE:View.GONE);
        for (Pane pane:panes) {
            boolean destination=!clipboard.isEmpty() && writableLocation(pane.location) && !pane.searchResults;
            pane.paste.setVisibility(destination?View.VISIBLE:View.GONE);
            if (destination) pane.paste.setContentDescription("Вставить сюда · "+pane.location.label+" "+pane.location.path);
        }
    }
    private void openSelected(boolean share) {
        List<FileEntry> list=requireSelection();
        if(list.size()==1&&!list.get(0).directory)openEntry(current(),list.get(0),share);
    }
    private void properties() {
        List<FileEntry> selected=requireSelection();
        if(selected.isEmpty())return;
        long size=0;
        for(FileEntry e:selected)if(!e.directory&&e.size>0)size+=e.size;
        new SettingsDialogBuilder(this).plainContent().setTitle("Свойства")
                .setMessage(selected.size()+" объектов\nФайлы: "+Formatter.formatFileSize(this,size)
                        +"\n"+current().location.label+"\n"+("incoming".equals(current().location.kind)
                        ?selected.get(0).name:selected.get(0).path))
                .setPositiveButton("Закрыть",null).show();
    }
    private void toggle(Pane pane,FileEntry item){if(!pane.selected.remove(item.path))pane.selected.add(item.path);render(pane);}
    private void navigate(Pane pane,String path){try{pane.location=pane.location.at(path);pane.selected.clear();pane.filter.setText("");saveLocation(pane);load(pane);}catch(Exception e){error(e);}}
    private void setLocation(Pane pane,FileLocation location){pane.location=location;pane.selected.clear();pane.filter.setText("");saveLocation(pane);load(pane);}
    private void saveLocation(Pane pane){settings.edit().putString("pane"+pane.index,pane.location.encode()).apply();}
    private void reloadBoth(){for(Pane p:panes)if(p!=null)load(p);}
    private void load(Pane pane) {
        if(pane.loading!=null)pane.loading.cancel(true);long generation=++pane.generation;FileLocation location=pane.location;
        pane.path.setText(location.path);pane.place.setText(location.label+" ▾");pane.searchResults=false;
        pane.entries=new ArrayList<>();render(pane);pane.summary.setText("Загрузка…");
        Context app=getApplicationContext();
        pane.loading=reads.submit(()->{try{List<FileEntry> entries=location.backend(app).list(location.path);
            main.post(()->{if(isDestroyed()||generation!=pane.generation)return;pane.entries=entries;Set<String> existing=new HashSet<>();for(FileEntry e:entries)existing.add(e.path);pane.selected.retainAll(existing);render(pane);});
        }catch(Exception failure){main.post(()->{if(isDestroyed()||generation!=pane.generation)return;pane.entries=new ArrayList<>();pane.selected.clear();render(pane);pane.summary.setText(FileTaskService.safeMessage(failure));});}});
    }
    private void render(Pane pane) {
        if(pane.list==null)return;updateActions();String filter=pane.filter.getText().toString().toLowerCase(Locale.ROOT);
        pane.visible=new ArrayList<>();for(FileEntry e:pane.entries)if((showHidden||!e.name.startsWith("."))&&e.name.toLowerCase(Locale.ROOT).contains(filter))pane.visible.add(e);
        Comparator<FileEntry> order=sort==1?Comparator.comparingLong((FileEntry e)->e.modified).reversed():sort==2?Comparator.comparingLong((FileEntry e)->e.size).reversed():Comparator.comparing(e->e.name.toLowerCase(Locale.ROOT));
        if ("incoming".equals(pane.location.kind) && sort == 0 && !settings.contains("sort"))
            order = Comparator.comparingLong((FileEntry e) -> e.modified).reversed();
        pane.visible.sort(Comparator.comparing((FileEntry e)->!e.directory).thenComparing(order));
        pane.summary.setText((pane.searchResults?"Результаты поиска · ":"")+pane.visible.size()+" объектов"+(pane.selected.isEmpty()?" · удерживайте для выбора":" · выбрано "+pane.selected.size()));
        pane.list.setAdapter(new BaseAdapter(){
            public int getCount(){return pane.visible.size();}public Object getItem(int position){return pane.visible.get(position);}public long getItemId(int position){return position;}
            public View getView(int position,View convert,ViewGroup parent){
                FileEntry e=pane.visible.get(position);LinearLayout row=new LinearLayout(FileManagerActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(7),dp(7),dp(7),dp(7));row.setMinimumHeight(dp(70));
                if(pane.selected.contains(e.path))row.setBackground(background(SettingsStyle.selected(FileManagerActivity.this)));
                TextView kind=text(e.directory?"ПАПКА":extension(e.name).toUpperCase(Locale.ROOT),e.directory?10:12,e.directory?accent:muted);kind.setGravity(Gravity.CENTER);kind.setBackground(background(SettingsStyle.input(FileManagerActivity.this)));row.addView(kind,new LinearLayout.LayoutParams(dp(55),dp(44)));
                LinearLayout labels=new LinearLayout(FileManagerActivity.this);labels.setOrientation(LinearLayout.VERTICAL);labels.setPadding(dp(12),0,dp(8),0);
                TextView name=text(e.name,19,ink);name.setSingleLine();name.setEllipsize(TextUtils.TruncateAt.MIDDLE);labels.addView(name);
                String detail=e.directory?"Папка":e.size<0?"Размер неизвестен":Formatter.formatFileSize(FileManagerActivity.this,e.size);
                if(e.modified>0)detail+="  ·  "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(e.modified));
                if(pane.searchResults && !"incoming".equals(pane.location.kind))detail=FilePaths.parent(e.path)+"  ·  "+detail;
                TextView sub=text(detail,13,muted);sub.setSingleLine();sub.setEllipsize(TextUtils.TruncateAt.MIDDLE);labels.addView(sub);row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
                CheckBox select=new CheckBox(FileManagerActivity.this);select.setFocusable(false);select.setFocusableInTouchMode(false);select.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));select.setChecked(pane.selected.contains(e.path));select.setContentDescription("Выбрать "+e.name);select.setOnClickListener(v->{activate(pane.index);toggle(pane,e);});row.addView(select,new LinearLayout.LayoutParams(dp(48),dp(48)));return row;
            }
        });
    }
    private static String extension(String name){int i=name.lastIndexOf('.');return i<0?"ФАЙЛ":name.substring(i+1).substring(0,Math.min(6,name.length()-i-1));}
    private List<FileEntry> selection(){List<FileEntry> result=new ArrayList<>();Pane p=current();for(FileEntry e:p.entries)if(p.selected.contains(e.path))result.add(e);
        List<FileEntry> roots=new ArrayList<>(result);result.removeIf(child->roots.stream().anyMatch(parent->parent.directory&&!parent.path.equals(child.path)&&FilePaths.contains(parent.path,child.path)));return result;}
    private List<FileEntry> requireSelection(){List<FileEntry> result=selection();if(result.isEmpty())message("Выберите файлы флажками или долгим нажатием");return result;}
    private void copySelection(boolean move){List<FileEntry> selected=requireSelection();if(selected.isEmpty())return;if(move&&"incoming".equals(current().location.kind)){message("Входящие можно скопировать в обычную папку");return;}if(move&&current().location.kind.equals("public")){message("Публичные файлы можно только копировать");return;}clipboardSource=current().location;clipboard=selected;cut=move;
        current().selected.clear();
        render(current());
        message("Выбрано "+selected.size()+". В папке назначения нажмите «Вставить сюда».");
    }
    private void paste() {
        if(clipboard.isEmpty()){message("Сначала выберите «Копировать» или «Вырезать»");return;}
        FileLocation src=clipboardSource,dst=current().location;List<FileEntry> files=new ArrayList<>(clipboard);boolean move=cut;Context app=getApplicationContext();
        new SettingsDialogBuilder(this).plainContent().setTitle(move?"Перенести файлы?":"Скопировать файлы?").setMessage(files.size()+" объектов → "+dst.label+dst.path+"\nПри совпадении имён будут сохранены оба файла.").setNegativeButton("Отмена",null).setPositiveButton("Начать",(d,w)->{
            if(startTask("Передача файлов",control->{FileBackend source=src.backend(app),dest=dst.backend(app);int done=0;
                for(FileEntry e:files){control.check();FileOperations.copy(source,e.path,dest,dst.path,e.name,move,control);done++;}
                return "Готово: "+done+" объектов → "+dst.label+dst.path;})){clipboard.clear();current().selected.clear();render(current());}
        }).show();
    }
    private void newFolder(){FileLocation dst=current().location;Context app=getApplicationContext();input("Новая папка","Новая папка",name->{FilePaths.name(name);startTask("Создание папки",c->{dst.backend(app).mkdir(FilePaths.child(dst.path,name));return "Папка создана";});});}
    private void rename(){List<FileEntry> list=requireSelection();if(list.size()!=1){if(!list.isEmpty())message("Для переименования выберите один объект");return;}FileEntry e=list.get(0);FileLocation src=current().location;Context app=getApplicationContext();
        input("Переименовать",e.name,name->{FilePaths.name(name);if(name.equals(e.name))return;startTask("Переименование",c->{FileBackend b=src.backend(app);String target=FilePaths.child(FilePaths.parent(e.path),name);
            if(b.stat(target)!=null)throw new IOException("Такое имя уже существует");
            if(b instanceof LocalFiles){java.nio.file.Files.move(((LocalFiles)b).resolve(e.path).toPath(),((LocalFiles)b).resolve(target).toPath());}
            else {FileOperations.copy(b,e.path,b,FilePaths.parent(e.path),name,true,c);}return "Переименовано: "+name;});});}
    private void delete(){List<FileEntry> files=requireSelection();if(files.isEmpty())return;FileLocation src=current().location;Context app=getApplicationContext();
        new SettingsDialogBuilder(this).plainContent().setTitle("Удалить выбранное?").setMessage(files.size()+" объектов, включая содержимое папок. Локальные файлы удаляются без корзины.").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,w)->startTask("Удаление",c->{FileBackend b=src.backend(app);if(!b.writable())throw new IOException("Хранилище только для чтения");for(FileEntry e:files)FileOperations.deleteTree(b,e.path,c,0);return "Удалено: "+files.size()+" объектов";})).show();}
    private boolean startTask(String title,FileTaskService.Task task){if(!FileTaskService.submit(getApplicationContext(),title,task)){message("Дождитесь завершения текущей операции");return false;}return true;}
    private void search(Pane pane){String query=pane.filter.getText().toString().trim();if(query.isEmpty()){message("Введите часть имени для поиска во вложенных папках");return;}
        if(pane.loading!=null)pane.loading.cancel(true);long generation=++pane.generation;FileLocation src=pane.location;Context app=getApplicationContext();pane.summary.setText("Поиск во вложенных папках…");
        pane.loading=reads.submit(()->{try{List<FileEntry> result=FileOperations.search(src.backend(app),src.path,query,new FileOperations.Control(null));main.post(()->{if(!isDestroyed()&&generation==pane.generation){pane.searchResults=true;pane.entries=result;pane.selected.clear();render(pane);}});}catch(Exception e){main.post(()->{if(!isDestroyed()&&generation==pane.generation)pane.summary.setText(FileTaskService.safeMessage(e));});}});
    }
    private void openDisk(Pane pane, FileLocation target) {
        loginPane=pane.index;
        loginTarget=target;
        reads.execute(()->{
            try {
                boolean connected=YandexDiskSession.get(getApplicationContext()).connected();
                main.post(()->{
                    if(isFinishing()||isDestroyed()||loginTarget!=target)return;
                    if(connected){ loginTarget=null;setLocation(pane,target); }
                    else startActivityForResult(new Intent(this,YandexDiskConnectActivity.class),LOGIN);
                });
            } catch (IOException failure) { main.post(()->error(failure)); }
        });
    }
    private void places(Pane pane) {
        List<String> labels=new ArrayList<>(Arrays.asList("Память устройства","Загрузки","Яндекс Диск","Открыть публичную ссылку","Подключить USB / SD через систему","Добавить эту папку в закладки"));
        List<FileLocation> extra=new ArrayList<>();
        File storage=new File("/storage");File[] volumes=storage.listFiles();if(volumes!=null)for(File volume:volumes)if(volume.isDirectory()&&!Arrays.asList("emulated","self").contains(volume.getName()))try{extra.add(new FileLocation("local",volume.getAbsolutePath(),"/","USB / SD · "+volume.getName()));}catch(Exception ignored){}
        for(android.content.UriPermission grant:getContentResolver().getPersistedUriPermissions())if(grant.isReadPermission()&&DocumentsContract.isTreeUri(grant.getUri()))try{extra.add(new FileLocation("tree",grant.getUri().toString(),"/","Подключённый накопитель"));}catch(Exception ignored){}
        for(String raw:new TreeSet<>(settings.getStringSet("bookmarks",Collections.emptySet())))try{extra.add(FileLocation.decode(raw));}catch(Exception ignored){}
        labels.add(PhoneFiles.LABEL);
        for(FileLocation l:extra)labels.add(l.label+" · "+l.path);
        new SettingsDialogBuilder(this).plainContent().setTitle("Места · панель "+(pane.index+1)).setItems(labels.toArray(new String[0]),(d,which)->{try{
            switch(which){
                case 0:setLocation(pane,new FileLocation("local",Environment.getExternalStorageDirectory().getAbsolutePath(),"/","Устройство"));break;
                case 1:setLocation(pane,new FileLocation("local",Environment.getExternalStorageDirectory().getAbsolutePath(),"/Download","Загрузки"));break;
                case 2:openDisk(pane,new FileLocation("disk","","/","Яндекс Диск"));break;
                case 3:input("Публичная ссылка Яндекс Диска","",value->setLocation(pane,FileLocation.publicLink(value)));break;
                case 4:treePane=pane.index;try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),TREE);}catch(ActivityNotFoundException e){message("Системный выбор папок отсутствует. Выберите USB / SD в списке мест.");}break;
                case 5:input("Название закладки",pane.location.label,name->{Set<String> bookmarks=new LinkedHashSet<>(settings.getStringSet("bookmarks",Collections.emptySet()));bookmarks.add(new FileLocation(pane.location.kind,pane.location.root,pane.location.path,name).encode());settings.edit().putStringSet("bookmarks",bookmarks).apply();message("Закладка сохранена");});break;
                case 6:setLocation(pane,FileLocation.incoming());break;
                default:
                    FileLocation target=extra.get(which-7);
                    if("disk".equals(target.kind))openDisk(pane,target);else setLocation(pane,target);
            }
        }catch(Exception e){error(e);}}).show();
    }
    private void more(){
        Pane pane=current();
        Map<String,Runnable> options=new LinkedHashMap<>();
        if (writableLocation(pane.location)) options.put("Новая папка",this::newFolder);
        if (!pane.visible.isEmpty()) options.put("Выделить все",()->{
            for(FileEntry entry:pane.visible)pane.selected.add(entry.path);
            render(pane);
        });
        options.put("Сортировать по имени",()->orderBy(0));
        options.put("Сначала новые",()->orderBy(1));
        options.put("Сначала большие",()->orderBy(2));
        options.put(showHidden?"Скрыть скрытые файлы":"Показать скрытые файлы",()->{
            showHidden=!showHidden;
            settings.edit().putBoolean("showHidden",showHidden).apply();
            for(Pane p:panes)render(p);
        });
        if(!settings.getStringSet("bookmarks",Collections.emptySet()).isEmpty())
            options.put("Удалить закладку",this::removeBookmark);
        if(!clipboard.isEmpty()) options.put("Отменить вставку",()->{
            clipboard.clear();clipboardSource=null;updateActions();
        });
        if("disk".equals(pane.location.kind)) options.put("Войти в Яндекс Диск повторно",()->{
            loginPane=pane.index;
            loginTarget=pane.location;
            startActivityForResult(new Intent(this,YandexDiskConnectActivity.class),LOGIN);
        });
        if(settings.contains("yandexSession")) options.put("Отключить Яндекс Диск",this::disconnectDisk);
        String[] items=options.keySet().toArray(new String[0]);
        new SettingsDialogBuilder(this).plainContent().setTitle("Файлы")
                .setItems(items,(dialog,index)->options.get(items[index]).run())
                .setNegativeButton("Закрыть",null).show();
    }
    private void orderBy(int order) {
        sort=order;
        settings.edit().putInt("sort",sort).apply();
        for(Pane p:panes)render(p);
    }
    private void removeBookmark() {
        List<String> values=new ArrayList<>(settings.getStringSet("bookmarks",Collections.emptySet()));
        List<String> names=new ArrayList<>();
        for(String v:values)try{FileLocation l=FileLocation.decode(v);names.add(l.label+" "+l.path);}
        catch(Exception e){names.add("Недоступная закладка");}
        new SettingsDialogBuilder(this).plainContent().setTitle("Удалить закладку")
                .setItems(names.toArray(new String[0]),(a,b)->{
                    Set<String> set=new LinkedHashSet<>(values);
                    set.remove(values.get(b));settings.edit().putStringSet("bookmarks",set).apply();
                }).setNegativeButton("Отмена",null).show();
    }
    private void disconnectDisk() {
        if(FileTaskService.busy){message("Сначала завершите передачу файлов");return;}
        new SettingsDialogBuilder(this).plainContent().setTitle("Отключить Яндекс Диск?")
                .setMessage("Локальные файлы останутся. Для следующего подключения потребуется вход.")
                .setNegativeButton("Отмена",null).setPositiveButton("Отключить",(a,b)->{
                    try{YandexDiskSession.disconnect(this);YandexDiskLoginActivity.clearWebSession();reloadBoth();}
                    catch(Exception e){error(e);}
                }).show();
    }
    private void archives(){
        List<FileEntry> selected=requireSelection();if(selected.isEmpty())return;
        FileLocation source=current().location,destination=panes[1-active].location;Context app=getApplicationContext();
        new SettingsDialogBuilder(this).plainContent().setTitle("ZIP · назначение: "+destination.label+destination.path)
                .setItems(new String[]{"Создать ZIP из выбранного","Распаковать выбранный ZIP"},(dialog,choice)->{
            if(choice==0)input("Имя архива","Архив.zip",name->{FilePaths.name(name);String fileName=name.toLowerCase(Locale.ROOT).endsWith(".zip")?name:name+".zip";
                startTask("Создание ZIP",c->{String path=FileArchives.create(source.backend(app),selected,destination.backend(app),destination.path,fileName,app.getCacheDir(),c);return "ZIP сохранён: "+path;});
            });
            else if(selected.size()!=1||selected.get(0).directory)message("Выберите один ZIP-файл");
            else startTask("Распаковка ZIP",c->{String path=FileArchives.extract(source.backend(app),selected.get(0),destination.backend(app),destination.path,app.getCacheDir(),c);return "Распаковано: "+path;});
        }).show();
    }
    private void openEntry(Pane pane,FileEntry entry,boolean share) {
        FileLocation location=pane.location;Context app=getApplicationContext();
        if ("incoming".equals(location.kind)) {
            openLocal(null, entry.path, share, entry.name);
            return;
        }
        if(location.kind.equals("local")){openLocal(new File(location.root),entry.path,share);return;}
        if(location.kind.equals("tree")){reads.submit(()->{try{Uri uri=new DocumentFiles(app.getContentResolver(),Uri.parse(location.root)).uri(entry.path);main.post(()->openUri(uri,entry.name,share));}catch(Exception e){main.post(()->error(e));}});return;}
        if(entry.directory)return;
        new SettingsDialogBuilder(this).plainContent().setTitle("Скачать файл для открытия?").setMessage(entry.name+"\nФайл будет сохранён в «Загрузки/Natro».").setNegativeButton("Отмена",null).setPositiveButton("Скачать",(d,w)->{
            // Only the explicit foreground screen may open a downloaded file; never background-install APKs.
            startTask("Скачивание",c->{File folder=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"Natro");if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Не удалось создать папку загрузки");LocalFiles target=new LocalFiles(folder);
                String path=FileOperations.copy(location.backend(app),entry.path,target,"/",entry.name,false,c);main.post(()->{if(!isDestroyed()&&!isFinishing())openLocal(folder,path,share);});return "Скачано: "+FilePaths.leaf(path);});
        }).show();
    }
    private void openLocal(File root, String path, boolean share) {
        openLocal(root, path, share, null);
    }
    private void openLocal(File root, String path, boolean share, String original) {
        int request = ++localOpenRequest;
        RecentFilesDialog source = recent != null && recent.showing() ? recent : null;
        reads.submit(() -> {
            try {
                File file;
                if (original != null) {
                    PhoneFiles backend = FileLocation.phoneFiles(this);
                    file = backend.resolve(root == null ? path : backend.path(root, path));
                } else file = new LocalFiles(root).resolve(path);
                if (!file.isFile()) throw new IOException("Файл больше недоступен");
                String name = original == null ? file.getName() : original;
                String authority = getPackageName()+".fileprovider";
                Uri uri = original == null ? FileProvider.getUriForFile(this, authority, file)
                        : FileProvider.getUriForFile(this, authority, file, name);
                main.post(() -> {
                    if (canOpenLocal(request, source) && openUri(uri, name, share) && !share)
                        RecentFileTimes.recordOpen(settings, file, System.currentTimeMillis());
                });
            } catch (Exception failure) {
                main.post(() -> { if (canOpenLocal(request, source)) error(failure); });
            }
        });
    }
    private boolean canOpenLocal(int request, RecentFilesDialog source) {
        return request == localOpenRequest && resumed && !isDestroyed() && !isFinishing()
                && (source == null || source.showing());
    }
    private boolean openUri(Uri uri,String name,boolean share){if(!resumed||isDestroyed()||isFinishing())return false;String ext=name.lastIndexOf('.')>=0?name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT):"";
        String mime=ext.equals("apk")?"application/vnd.android.package-archive":MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);if(mime==null)mime="application/octet-stream";
        Intent intent=share?new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,uri):new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime);
        intent.setClipData(ClipData.newRawUri(name,uri));intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivity(share?Intent.createChooser(intent,"Поделиться файлом"):intent);return true;}catch(ActivityNotFoundException e){message("Нет приложения для открытия этого типа файла");return false;}
    }
    private interface Entered {void accept(String text)throws Exception;}
    private void input(String title,String value,Entered accept){EditText field=new EditText(this);field.setText(value);field.setSingleLine();field.setSelectAllOnFocus(true);field.setPadding(dp(24),dp(12),dp(24),dp(12));AlertDialog dialog=new SettingsDialogBuilder(this).plainContent().setTitle(title).setView(field).setNegativeButton("Отмена",null).setPositiveButton("Готово",null).create();dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{accept.accept(field.getText().toString());dialog.dismiss();}catch(Exception e){field.setError(FileTaskService.safeMessage(e));}}));dialog.show();}
    private void message(String value){Toast.makeText(this,value,Toast.LENGTH_LONG).show();}
    private void error(Exception e){if(!isDestroyed())new SettingsDialogBuilder(this).plainContent().setTitle("Не удалось выполнить").setMessage(FileTaskService.safeMessage(e)).setPositiveButton("Закрыть",null).show();}
    @Override protected void onResume(){super.onResume();resumed=true;main.post(poll);if(recent!=null && recent.showing())recent.refresh();}
    @Override protected void onPause(){resumed=false;localOpenRequest++;main.removeCallbacks(poll);super.onPause();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);for(Pane p:panes)state.putString("pane"+p.index,p.location.encode());state.putInt("active",active);
        state.putInt("treePane",treePane);
        state.putInt("loginPane",loginPane);
        if(loginTarget!=null)state.putString("loginTarget",loginTarget.encode());
        state.putBoolean("showRecent",recent!=null && recent.showing());}
    @Override protected void onDestroy(){if(recent!=null && recent.showing())recent.dismiss();main.removeCallbacksAndMessages(null);reads.shutdownNow();super.onDestroy();}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] result){super.onRequestPermissionsResult(code,permissions,result);if(code==STORAGE){reloadBoth();if(recent!=null && recent.showing())recent.refresh();}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);
        if(request==LOGIN){
            if(result==RESULT_OK&&loginTarget!=null){
                activate(loginPane);
                setLocation(panes[loginPane],loginTarget);
            }
            loginTarget=null;
            return;
        }
        if(result!=RESULT_OK)return;
        if(request==TREE&&data!=null&&data.getData()!=null){try{Uri uri=data.getData();getContentResolver().takePersistableUriPermission(uri,data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION));setLocation(panes[treePane],new FileLocation("tree",uri.toString(),"/","USB / SD"));}catch(Exception e){error(e);}}
    }
}
