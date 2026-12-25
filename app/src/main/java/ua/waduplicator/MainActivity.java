package ua.waduplicator;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.MimeTypeMap;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** User-mediated sharing via Android's public intents. No chat reading or automatic sending. */
public class MainActivity extends Activity {
    private static final int PICK_FILES = 42;
    private static final int MAX_ATTACHMENTS = 30;
    private static final int MAX_PAIRS = 30;
    private static final String WA = "com.whatsapp";
    private static final String WA_BUSINESS = "com.whatsapp.w4b";
    private static final int GREEN = 0xff128c7e;
    private static final int BRIGHT = 0xff25d366;

    private SharedPreferences prefs;
    private boolean dark;
    private int bg, fg, card, muted;
    private EditText message;
    private LinearLayout screen, attachmentsPanel;
    private TextView pairHint, sendHint;
    private Button sendButton, pairButton;
    private static volatile String stage="before onCreate";
    private static boolean crashHandlerInstalled=false;
    private static final String CRASH_KEY="last_launch_failure";
    private static final String CRASH_PENDING="diagnostic_pending_251";
    private final ArrayList<Attachment> attachments = new ArrayList<>();
    private final ArrayList<Pair> pairs = new ArrayList<>();
    private int activePair = -1;
    private boolean importing = false;
    private String pickerMime = "*/*";

    private static final class Attachment {
        final Uri uri;
        final String name, mime;
        final long bytes;
        Attachment(Uri uri, String name, String mime, long bytes) {
            this.uri = uri; this.name = name; this.mime = mime; this.bytes = bytes;
        }
    }
    private static final class Pair {
        final String first, second;
        Pair(String a,String b){first=a;second=b;}
        String label(){return first+"  +  "+second;}
    }

    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout line(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private LinearLayout.LayoutParams wrap(){return new LinearLayout.LayoutParams(-1,-2);}
    private GradientDrawable rounded(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;}
    private void addText(LinearLayout p,String value,int size,int color){p.addView(text(value,size,color),wrap());}
    private void gap(LinearLayout p,int size){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(size)));}
    private Button button(String label,Runnable task,boolean primary){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(14);
        b.setTextColor(primary?Color.WHITE:fg);b.setBackground(rounded(primary?GREEN:card,12));
        b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setPadding(dp(8),dp(6),dp(8),dp(6));
        b.setOnClickListener(v->task.run());return b;
    }
    private void addButton(LinearLayout p,String label,Runnable task,boolean primary){
        LinearLayout.LayoutParams lp=wrap();lp.topMargin=dp(8);p.addView(button(label,task,primary),lp);
    }
    private void buttonRow(LinearLayout p,String a,Runnable ar,String b,Runnable br){
        LinearLayout row=line();LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1);
        LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1);right.leftMargin=dp(8);
        row.addView(button(a,ar,false),left);row.addView(button(b,br,false),right);
        LinearLayout.LayoutParams lp=wrap();lp.topMargin=dp(8);p.addView(row,lp);
    }
    private EditText edit(String hint,String value,int lines){
        EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setTextColor(fg);e.setHintTextColor(muted);
        e.setTextSize(16);e.setMinLines(lines);e.setGravity(Gravity.TOP|Gravity.START);e.setPadding(dp(12),dp(12),dp(12),dp(12));
        GradientDrawable shape=rounded(card,13);shape.setStroke(dp(1),dark?0xff34564f:0xffabd1c5);e.setBackground(shape);return e;
    }

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("settings",MODE_PRIVATE);
        installCrashHandler(getApplicationContext());
        try{
            if(Boolean.TRUE.equals(prefs.getAll().get(CRASH_PENDING))){showErrorScreen();return;}
            stage="settings";
            Object previousTheme=prefs.getAll().get("dark");
            dark=!(previousTheme instanceof Boolean)||Boolean.TRUE.equals(previousTheme);
            loadPairs();
            if(state!=null)pickerMime=state.getString("picker_mime","*/*");
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            stage="main screen";
            buildScreen();
            stage="restore attachments";
            try{restoreAttachments(state);renderAttachments();}
            catch(RuntimeException|LinkageError e){recordFailure("restore attachments",e);toast("Не удалось восстановить вложения. Выберите файлы заново.");}
            stage="incoming intent";
            if(state==null || !state.getBoolean("launch_consumed",false)) receiveShare(getIntent());
            stage="ready";
        }catch(RuntimeException|LinkageError error){
            recordFailure(stage,error);showErrorScreen();
        }
    }
    private static synchronized void installCrashHandler(Context context){
        if(crashHandlerInstalled)return;
        crashHandlerInstalled=true;
        final Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        final SharedPreferences local=context.getSharedPreferences("settings",Context.MODE_PRIVATE);
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            try{local.edit().putString(CRASH_KEY,failureInfo(stage,error)).putBoolean(CRASH_PENDING,true).commit();}
            catch(Exception ignored){}
            if(previous!=null)previous.uncaughtException(thread,error);
        });
    }
    private static String failureInfo(String where,Throwable error){
        StringBuilder b=new StringBuilder("WA Duplicator 2.5.1\nAndroid API ").append(Build.VERSION.SDK_INT)
            .append("\nЭтап: ").append(where).append("\n").append(error.getClass().getName());
        Throwable cause=error;
        for(int j=0;cause!=null&&j<3;j++,cause=cause.getCause()){
            if(j>0)b.append("\nПричина: ").append(cause.getClass().getName());
            StackTraceElement[] frames=cause.getStackTrace();
            for(int i=0;i<Math.min(10,frames.length);i++)b.append("\n").append(frames[i]);
        }
        return b.toString();
    }
    private void recordFailure(String where,Throwable error){
        android.util.Log.e("WADuplicator",where,error);
        try{prefs.edit().putString(CRASH_KEY,failureInfo(where,error)).commit();}catch(Exception ignored){}
    }
    private void copyDiagnostic(){
        String info=safeString(CRASH_KEY,"Нет записанных сбоев.");
        ClipboardManager clipboard=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        if(clipboard!=null)clipboard.setPrimaryClip(ClipData.newPlainText("WA Duplicator diagnostic",info));
        toast("Диагностика скопирована");
    }
    private String safeString(String key,String fallback){
        try{return prefs.getString(key,fallback);}catch(ClassCastException e){return fallback;}
    }
    private void showErrorScreen(){
        ScrollView scroll=new ScrollView(this);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(48),dp(20),dp(32));scroll.addView(box);
        TextView title=new TextView(this);title.setText("WA Duplicator — ошибка запуска");title.setTextSize(24);box.addView(title);
        TextView info=new TextView(this);info.setText(safeString(CRASH_KEY,"Неизвестная ошибка."));info.setTextIsSelectable(true);box.addView(info);
        Button copy=new Button(this);copy.setText("Копировать диагностику");copy.setOnClickListener(v->copyDiagnostic());box.addView(copy);
        Button retry=new Button(this);retry.setText("Повторить запуск");retry.setOnClickListener(v->{prefs.edit().remove(CRASH_PENDING).commit();recreate();});box.addView(retry);
        setContentView(scroll);
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        if(Boolean.TRUE.equals(prefs.getAll().get(CRASH_PENDING))||message==null){toast("Сначала восстановите запуск приложения");return;}
        receiveShare(intent);
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        ArrayList<String> uris=new ArrayList<>();
        for(Attachment a:attachments)uris.add(a.uri.toString());
        out.putStringArrayList("visible_uris",uris);
        out.putBoolean("launch_consumed",true);
        out.putString("picker_mime",pickerMime);
    }
    private void buildScreen(){
        bg=dark?0xff101918:0xfff3f7f5;fg=dark?0xffeef9f6:0xff142822;
        card=dark?0xff202f2d:0xffe3efe9;muted=dark?0xffa4bdb4:0xff526a61;
        // Use the same simple native ScrollView layout as the working 2.4 release.
        // No custom edge-to-edge controllers or spinner adapters during startup.
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
        screen=column();screen.setBackgroundColor(bg);screen.setPadding(dp(18),dp(48),dp(18),dp(32));
        scroll.addView(screen);
        LinearLayout header=line();TextView name=text("WA Duplicator",27,dark?BRIGHT:0xff08785d);
        name.setTypeface(null,Typeface.BOLD);header.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        Button theme=button(dark?"☀":"☾",()->{dark=!dark;prefs.edit().putBoolean("dark",dark).apply();buildScreen();},false);
        theme.setContentDescription(dark?"Светлая тема":"Тёмная тема");header.addView(theme,new LinearLayout.LayoutParams(dp(48),dp(48)));
        screen.addView(header,wrap());
        addText(screen,"2.5.1 MULTIMEDIA",13,muted);gap(screen,12);
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        LinearLayout body=column();body.setFocusableInTouchMode(true);screen.addView(body,wrap());
        sendButton=null;sendHint=null;pairButton=null;pairHint=null;attachmentsPanel=null;

        TextView groupsTitle=text("Пары групп",16,fg);groupsTitle.setTypeface(null,Typeface.BOLD);body.addView(groupsTitle);
        gap(body,4);
        pairButton=button(pairLabel(),this::choosePair,false);body.addView(pairButton,wrap());
        pairHint=text("",12,muted);body.addView(pairHint,wrap());updatePairHint();
        buttonRow(body,"Добавить пару",()->pairDialog(-1),"Изменить / удалить",()->{
            if(activePair<0||activePair>=pairs.size()){toast("Выберите сохранённую пару");return;}
            int selected=activePair;
            new AlertDialog.Builder(this).setTitle(pairs.get(selected).label()).setItems(new String[]{"Изменить","Удалить"},(d,i)->{
                if(i==0)pairDialog(selected);else new AlertDialog.Builder(this).setTitle("Удалить сохранённую пару?")
                    .setMessage("Чаты и сообщения в WhatsApp не изменятся.").setNegativeButton("Отмена",null)
                    .setPositiveButton("Удалить",(x,y)->{pairs.remove(selected);activePair=-1;savePairs();buildScreen();}).show();
            }).show();
        });
        gap(body,18);

        TextView draftTitle=text("Сообщение или подпись",16,fg);draftTitle.setTypeface(null,Typeface.BOLD);body.addView(draftTitle);
        gap(body,6);
        message=edit("Введите сообщение…",safeString("draft",""),4);
        message.setMaxLines(9);body.addView(message,wrap());
        message.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int c,int f){}
            public void onTextChanged(CharSequence s,int a,int b,int c){prefs.edit().putString("draft",s.toString()).apply();updateSendLabel();}
            public void afterTextChanged(Editable e){}
        });
        buttonRow(body,"Копировать текст",this::copyText,"Очистить текст",()->message.setText(""));
        gap(body,18);

        TextView attachTitle=text("Вложения",16,fg);attachTitle.setTypeface(null,Typeface.BOLD);body.addView(attachTitle);
        buttonRow(body,"Фото / GIF",()->pick("image/*"),"Видео",()->pick("video/*"));
        addButton(body,"📎  Выбрать файлы",()->pick("*/*"),false);
        sendButton=button("Отправить в WhatsApp",()->send(WA),true);
        LinearLayout.LayoutParams sendLayout=wrap();sendLayout.topMargin=dp(10);body.addView(sendButton,sendLayout);
        sendHint=text("",12,muted);sendHint.setGravity(Gravity.CENTER);
        sendHint.setPadding(0,dp(6),0,0);body.addView(sendHint,wrap());
        attachmentsPanel=column();body.addView(attachmentsPanel,wrap());
        renderAttachments();gap(body,12);
        addButton(body,"О приложении",()->new AlertDialog.Builder(this).setTitle("WA Duplicator 2.5.1")
            .setMessage("Разработчик: Dibo\n2026\n\nТекст, фото, GIF, видео, документы.\nПриложение не читает чаты и не отправляет файлы самостоятельно. Получателей и отправку подтверждаете в WhatsApp. Доступ только к выбранным файлам, без общего разрешения на память.").setPositiveButton("OK",null).show(),false);
        gap(body,10);
        addText(body,"Черновик текста сохраняется автоматически. Выбранные через системный проводник файлы могут сохраняться в черновике, если Android разрешил постоянный доступ.",12,muted);
        gap(body,6);

        if(!safeString(CRASH_KEY,"").isEmpty())addButton(body,"Диагностика последнего сбоя",()->new AlertDialog.Builder(this)
            .setTitle("Диагностика").setMessage(safeString(CRASH_KEY,"Нет записи")).setNegativeButton("Закрыть",null)
            .setPositiveButton("Копировать",(d,w)->copyDiagnostic()).show(),false);
        updateSendLabel();
        setContentView(scroll);
        body.requestFocus();
    }
    private String pairLabel(){
        return activePair>=0&&activePair<pairs.size()?pairs.get(activePair).label()+"  ▾":"Выбрать пару групп  ▾";
    }
    private void choosePair(){
        ArrayList<String> names=new ArrayList<>();
        names.add("Без сохранённой пары");for(Pair p:pairs)names.add(p.label());
        new AlertDialog.Builder(this).setTitle("Пара групп").setItems(names.toArray(new String[0]),(d,i)->{
            activePair=i-1;prefs.edit().putInt("active_pair",activePair).apply();updatePairHint();
        }).setNegativeButton("Отмена",null).show();
    }
    private void updatePairHint(){
        if(pairButton!=null)pairButton.setText(pairLabel());
        if(pairHint==null)return;
        if(activePair>=0&&activePair<pairs.size()){
            Pair p=pairs.get(activePair);pairHint.setText("В WhatsApp выберите обе группы: «"+p.first+"» и «"+p.second+"».");
        }else pairHint.setText("Сохраните названия двух групп для быстрого выбора. Чаты выбираются вручную.");
    }
    private void loadPairs(){
        pairs.clear();
        try{
            JSONArray array=new JSONArray(safeString("pairs_json","[]"));
            for(int i=0;i<array.length()&&pairs.size()<MAX_PAIRS;i++){
                JSONObject p=array.getJSONObject(i);String a=p.optString("first").trim(),b=p.optString("second").trim();
                if(!a.isEmpty()&&!b.isEmpty()&&!a.equalsIgnoreCase(b))pairs.add(new Pair(a,b));
            }
        }catch(Exception ignored){}
        try{activePair=prefs.getInt("active_pair",-1);}catch(ClassCastException e){activePair=-1;}
        if(activePair<0||activePair>=pairs.size())activePair=-1;
    }
    private void savePairs(){
        JSONArray array=new JSONArray();
        for(Pair p:pairs){
            try{JSONObject o=new JSONObject();o.put("first",p.first);o.put("second",p.second);array.put(o);}catch(Exception ignored){}
        }
        prefs.edit().putString("pairs_json",array.toString()).putInt("active_pair",activePair).apply();
    }
    private void pairDialog(int index){
        if(index<0&&pairs.size()>=MAX_PAIRS){toast("Максимум "+MAX_PAIRS+" пар");return;}
        LinearLayout content=column();content.setPadding(dp(18),dp(10),dp(18),dp(10));
        EditText first=new EditText(this),second=new EditText(this);
        first.setHint("Название первой группы");second.setHint("Название второй группы");
        first.setSingleLine(true);second.setSingleLine(true);
        first.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
        second.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
        if(index>=0){first.setText(pairs.get(index).first);second.setText(pairs.get(index).second);}
        content.addView(first,wrap());content.addView(second,wrap());
        AlertDialog d=new AlertDialog.Builder(this).setTitle(index<0?"Новая пара групп":"Изменить пару").setView(content)
            .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            String a=first.getText().toString().trim(),b=second.getText().toString().trim();
            if(a.isEmpty()||b.isEmpty()){toast("Введите оба названия");return;}
            if(a.equalsIgnoreCase(b)){toast("Укажите две разные группы");return;}
            for(int i=0;i<pairs.size();i++){
                if(i==index)continue;Pair p=pairs.get(i);
                if((p.first.equalsIgnoreCase(a)&&p.second.equalsIgnoreCase(b))||(p.first.equalsIgnoreCase(b)&&p.second.equalsIgnoreCase(a))){
                    toast("Такая пара уже сохранена");return;
                }
            }
            if(index<0){pairs.add(new Pair(a,b));activePair=pairs.size()-1;}
            else{pairs.set(index,new Pair(a,b));activePair=index;}
            savePairs();d.dismiss();buildScreen();
        }));d.show();
    }
    private void copyText(){
        String value=message.getText().toString();if(value.isEmpty()){toast("Нет текста для копирования");return;}
        ClipboardManager clipboard=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        if(clipboard!=null){clipboard.setPrimaryClip(ClipData.newPlainText("Сообщение",value));toast("Текст скопирован");}
    }

    private static boolean validContent(Uri uri){return uri!=null&&"content".equals(uri.getScheme());}
    private Attachment describe(Uri uri,String fallbackMime){
        String name="Вложение";long size=-1;String mime=null;
        try(Cursor cursor=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst()){
                int nameIndex=cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int sizeIndex=cursor.getColumnIndex(OpenableColumns.SIZE);
                if(nameIndex>=0&&!cursor.isNull(nameIndex))name=cursor.getString(nameIndex);
                if(sizeIndex>=0&&!cursor.isNull(sizeIndex))size=cursor.getLong(sizeIndex);
            }
        }catch(Exception ignored){}
        try{mime=getContentResolver().getType(uri);}catch(Exception ignored){}
        if(mime==null||mime.isEmpty()||mime.contains("*")||"application/octet-stream".equalsIgnoreCase(mime)){
            int dot=name.lastIndexOf('.');
            if(dot>=0&&dot<name.length()-1){
                String extension=name.substring(dot+1).toLowerCase(Locale.ROOT);
                String inferred=MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
                if(inferred!=null)mime=inferred;
                if("gif".equals(extension))mime="image/gif";
                else if("pdf".equals(extension))mime="application/pdf";
            }
        }
        if(mime==null||mime.isEmpty()||mime.contains("*")){
            mime=ShareRules.normalize(fallbackMime);
        }
        return new Attachment(uri,name,ShareRules.normalize(mime),size);
    }
    private void pick(String type){
        if(attachments.size()>=MAX_ATTACHMENTS){toast("Максимум "+MAX_ATTACHMENTS+" вложений. Удалите ненужные.");return;}
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        pickerMime=type;
        intent.setType(type);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(intent,PICK_FILES);}catch(ActivityNotFoundException e){toast("Системный проводник не найден");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=PICK_FILES||result!=RESULT_OK||data==null)return;
        LinkedHashSet<Uri> found=new LinkedHashSet<>();
        if(data.getData()!=null)found.add(data.getData());
        ClipData clip=data.getClipData();
        if(clip!=null)for(int i=0;i<clip.getItemCount();i++)if(clip.getItemAt(i).getUri()!=null)found.add(clip.getItemAt(i).getUri());
        addAttachments(found,data.getType()!=null?data.getType():pickerMime,true,data.getFlags());
    }
    private boolean contains(Uri uri){for(Attachment a:attachments)if(a.uri.equals(uri))return true;return false;}
    private void addAttachments(Iterable<Uri> uris,String mime,boolean fromPicker,int flags){
        int added=0, skipped=0;
        for(Uri uri:uris){
            if(!validContent(uri)){skipped++;continue;}
            if(contains(uri))continue;
            if(attachments.size()>=MAX_ATTACHMENTS){skipped++;continue;}
            if(fromPicker&&(flags&Intent.FLAG_GRANT_READ_URI_PERMISSION)!=0){
                try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
            }
            attachments.add(describe(uri,mime));added++;
        }
        persistAttachments();renderAttachments();
        if(skipped>0)toast("Добавлено: "+added+". Пропущено: "+skipped+" (лимит "+MAX_ATTACHMENTS+" или недоступный тип адреса).");
        else if(added==0)toast("Новых файлов нет");
    }
    private Set<String> persistedReadUris(){
        Set<String> result=new HashSet<>();
        try{for(UriPermission p:getContentResolver().getPersistedUriPermissions())if(p.isReadPermission())result.add(p.getUri().toString());}catch(Exception ignored){}
        return result;
    }
    private void persistAttachments(){
        Set<String> readable=persistedReadUris();JSONArray a=new JSONArray();
        for(Attachment file:attachments)if(readable.contains(file.uri.toString()))a.put(file.uri.toString());
        prefs.edit().putString("attachments_json",a.toString()).apply();
    }
    private void restoreAttachments(Bundle state){
        Set<String> persistent=persistedReadUris();LinkedHashSet<String> uris=new LinkedHashSet<>();
        try{JSONArray stored=new JSONArray(safeString("attachments_json","[]"));for(int i=0;i<stored.length();i++){
            String path=stored.getString(i);if(persistent.contains(path))uris.add(path);
        }}catch(Exception ignored){}
        if(state!=null){
            ArrayList<String> previous=state.getStringArrayList("visible_uris");
            if(previous!=null)uris.addAll(previous);
        }
        for(String s:uris){
            if(attachments.size()>=MAX_ATTACHMENTS)break;
            Uri uri=Uri.parse(s);
            if(validContent(uri))attachments.add(describe(uri,null));
        }
        persistAttachments();
    }
    private void release(Uri uri){
        try{getContentResolver().releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
    }
    private void removeAttachment(Attachment file){
        attachments.remove(file);release(file.uri);persistAttachments();renderAttachments();
    }
    private void clearAttachments(){
        for(Attachment a:attachments)release(a.uri);
        attachments.clear();persistAttachments();renderAttachments();
    }
    private String fileSize(long bytes){
        if(bytes<0)return "";
        if(bytes>=1024L*1024*1024)return String.format(Locale.US,"%.2f ГБ",bytes/(1024.0*1024*1024));
        if(bytes>=1024L*1024)return String.format(Locale.US,"%.1f МБ",bytes/(1024.0*1024));
        if(bytes>=1024)return String.format(Locale.US,"%.1f КБ",bytes/1024.0);
        return bytes+" Б";
    }
    private String kind(Attachment a){
        if("image/gif".equals(a.mime))return "GIF";
        if(a.mime.startsWith("image/"))return "Фото";
        if(a.mime.startsWith("video/"))return "Видео";
        if("application/pdf".equals(a.mime))return "PDF";
        if(a.mime.startsWith("audio/"))return "Аудио";
        return "Файл";
    }
    private void renderAttachments(){
        if(attachmentsPanel==null)return;attachmentsPanel.removeAllViews();
        gap(attachmentsPanel,8);
        if(attachments.isEmpty()){addText(attachmentsPanel,"Нет вложений",13,muted);updateSendLabel();return;}
        addText(attachmentsPanel,"Выбрано: "+attachments.size()+" / "+MAX_ATTACHMENTS,13,muted);
        for(Attachment file:attachments){
            LinearLayout row=line();row.setPadding(dp(12),dp(8),dp(8),dp(8));row.setBackground(rounded(card,12));
            LinearLayout detail=column();TextView name=text(file.name,15,fg);name.setMaxLines(2);detail.addView(name);
            String description=kind(file)+(file.bytes>=0?" · "+fileSize(file.bytes):"");
            detail.addView(text(description,12,muted));row.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
            Button remove=button("×",()->removeAttachment(file),false);remove.setContentDescription("Убрать "+file.name+" из черновика");
            row.addView(remove,new LinearLayout.LayoutParams(dp(44),dp(44)));
            LinearLayout.LayoutParams lp=wrap();lp.topMargin=dp(5);attachmentsPanel.addView(row,lp);
        }
        addButton(attachmentsPanel,"Убрать все вложения",this::clearAttachments,false);
        updateSendLabel();
    }
    private void updateSendLabel(){
        if(sendButton==null)return;
        sendButton.setText(attachments.isEmpty()?"Отправить текст в WhatsApp":"Отправить в WhatsApp ("+attachments.size()+")");
        if(sendHint!=null)sendHint.setText(attachments.isEmpty()?"Выберите группы и подтвердите отправку в WhatsApp.":"Проверьте вложения и подпись в WhatsApp. Если подпись не перенеслась, скопируйте текст.");
    }

    /** Accept the user's ordinary Share action from Gallery/Files without sending automatically. */
    @SuppressWarnings("deprecation")
    private void receiveShare(Intent intent){
        if(intent==null||importing)return;
        String action=intent.getAction();
        if(!Intent.ACTION_SEND.equals(action)&&!Intent.ACTION_SEND_MULTIPLE.equals(action))return;
        LinkedHashSet<Uri> found=new LinkedHashSet<>();
        String incomingText="";
        try{
            CharSequence extra=intent.getCharSequenceExtra(Intent.EXTRA_TEXT);if(extra!=null)incomingText=extra.toString();
            if(Intent.ACTION_SEND.equals(action)){
                Uri uri=intent.getParcelableExtra(Intent.EXTRA_STREAM);if(validContent(uri))found.add(uri);
            }else{
                ArrayList<Uri> list=intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                if(list!=null)for(Uri uri:list)if(validContent(uri))found.add(uri);
            }
            ClipData clip=intent.getClipData();
            if(clip!=null)for(int i=0;i<clip.getItemCount()&&found.size()<MAX_ATTACHMENTS;i++){
                Uri uri=clip.getItemAt(i).getUri();if(validContent(uri))found.add(uri);
            }
        }catch(Exception e){toast("Не удалось прочитать часть вложений");}
        setIntent(new Intent(this,MainActivity.class));
        if(found.isEmpty()&&incomingText.isEmpty()){toast("Нет доступных вложений или текста");return;}
        final String newText=incomingText, mime=intent.getType();
        Runnable add=()->{
            if(!newText.isEmpty()){
                String old=message.getText().toString();
                message.setText(old.isEmpty()?newText:old+"\n"+newText);
            }
            if(!found.isEmpty())addAttachments(found,mime,false,0);
            importing=false;
        };
        if(!attachments.isEmpty()||!message.getText().toString().isEmpty()){
            importing=true;
            new AlertDialog.Builder(this).setTitle("Добавить к черновику?")
                .setMessage("Получено файлов: "+found.size()+(!newText.isEmpty()?" и текст":"")+". Ничего пока не отправлено.")
                .setNegativeButton("Отмена",(d,w)->importing=false)
                .setNeutralButton("Заменить",(d,w)->{clearAttachments();message.setText("");add.run();})
                .setPositiveButton("Добавить",(d,w)->add.run())
                .setOnCancelListener(d->importing=false).show();
        }else add.run();
    }

    /** Conservative MIME group: mixed media/doc types must be sent separately. */
    private String commonMime(){
        ArrayList<String> types=new ArrayList<>();
        for(Attachment a:attachments)types.add(a.mime);
        return ShareRules.combinedMime(types);
    }
    private void send(String pkg){
        String value=message.getText().toString();
        if(value.trim().isEmpty()&&attachments.isEmpty()){toast("Введите текст или выберите файл");return;}
        String mime=attachments.isEmpty()?"text/plain":commonMime();
        if(mime==null){
            new AlertDialog.Builder(this).setTitle("Разные типы вложений")
                .setMessage("Отправьте фото, видео и документы отдельными наборами. WhatsApp может не принять смешанные типы файлов. Уберите лишние типы из списка.")
                .setPositiveButton("OK",null).show();return;
        }
        if(activePair>=0&&activePair<pairs.size()){
            Pair p=pairs.get(activePair);
            new AlertDialog.Builder(this).setTitle("Выберите две группы")
                .setMessage("В WhatsApp отметьте:\n• "+p.first+"\n• "+p.second+"\n\nЗатем проверьте вложения и нажмите отправку самостоятельно.")
                .setNegativeButton("Отмена",null).setPositiveButton("Открыть WhatsApp",(d,w)->launchShare(pkg,value,mime)).show();
        }else launchShare(pkg,value,mime);
    }
    private void launchShare(String pkg,String value,String mime){
        Intent intent=new Intent(attachments.size()>1?Intent.ACTION_SEND_MULTIPLE:Intent.ACTION_SEND);
        intent.setType(mime);intent.setPackage(pkg);
        if(!value.isEmpty())intent.putExtra(Intent.EXTRA_TEXT,value);
        if(!attachments.isEmpty()){
            ArrayList<Uri> uris=new ArrayList<>();
            for(Attachment file:attachments)uris.add(file.uri);
            if(uris.size()==1)intent.putExtra(Intent.EXTRA_STREAM,uris.get(0));
            else intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);
            ClipData clip=new ClipData("Вложения",new String[]{mime},new ClipData.Item(uris.get(0)));
            for(int i=1;i<uris.size();i++)clip.addItem(new ClipData.Item(uris.get(i)));
            intent.setClipData(clip);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        try{startActivity(intent);}
        catch(ActivityNotFoundException e){
            if(WA.equals(pkg))new AlertDialog.Builder(this).setTitle("WhatsApp недоступен")
                .setMessage("Обычный WhatsApp не найден или не принимает выбранный тип файлов. Попробовать WhatsApp Business?")
                .setNegativeButton("Отмена",null).setPositiveButton("Business",(d,w)->launchShare(WA_BUSINESS,value,mime)).show();
            else toast("WhatsApp Business недоступен для этого типа файлов");
        }catch(SecurityException e){toast("Нет доступа к одному из файлов. Уберите его и выберите заново.");}
        catch(Exception e){toast("Не удалось открыть WhatsApp. Попробуйте отправить один файл.");}
    }
    private void toast(String value){Toast.makeText(this,value,Toast.LENGTH_LONG).show();}
}
