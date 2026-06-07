package jo.edu.yu.monitor;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.media.*;
import android.os.*;
import android.util.Log;
import android.webkit.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.*;

public class MainActivity extends AppCompatActivity {
    private static final String TAG="YUMonitor";
    private static final String SIS="https://sis.yu.edu.jo";
    private static final String CTRL="file:///android_asset/control.html";
    private static final String CH="yu_ch";
    private static final String PR="yu_pr";
    private WebView wv;
    private Handler h=new Handler(Looper.getMainLooper());
    private boolean monitoring=false,onCtrl=false;
    private int interval=30,nid=1000;

    private static final String JS="(function(){"+
        "if(!window.__yuC)return;"+
        "var now=new Date().toLocaleTimeString('ar-SA',{hour:'2-digit',minute:'2-digit'});"+
        "var res=[];"+
        "document.querySelectorAll('table').forEach(function(t){"+
        "var hdrs=[];var hr=t.querySelector('tr');"+
        "if(hr)hr.querySelectorAll('th,td').forEach(function(h,i){hdrs[i]=h.textContent.trim();});"+
        "var si=-1,ci=-1;"+
        "hdrs.forEach(function(h,i){"+
        "if(h.indexOf('المقاعد')!==-1||h.indexOf('متاحة')!==-1)si=i;"+
        "if(h.indexOf('شعبة')!==-1||h.indexOf('رقم')!==-1)ci=i;});"+
        "t.querySelectorAll('tr').forEach(function(row,ri){"+
        "if(ri===0)return;"+
        "var cells=row.querySelectorAll('td');"+
        "if(si>=0&&cells.length>si){"+
        "var s=parseInt(cells[si].textContent.trim());"+
        "var sec=ci>=0?cells[ci].textContent.trim():'';"+
        "if(!isNaN(s))res.push({seats:s,sec:sec,row:row.textContent.trim().substring(0,200)});"+
        "}else{"+
        "var rt=row.textContent;"+
        "var m=rt.match(/(\\d{1,3})\\s*\\/\\s*(\\d{1,3})/);"+
        "if(m){var av=parseInt(m[2])-parseInt(m[1]);"+
        "if(av>=0)res.push({seats:av,row:rt.trim().substring(0,200)});}"+
        "}});});"+
        "window.__yuC.forEach(function(c){"+
        "if(!c.active)return;c.lastCheck=now;"+
        "c.sections.forEach(function(s){"+
        "if(s.found)return;"+
        "var m=res.find(function(r){"+
        "return r.seats>0&&(r.row.indexOf(s.num)!==-1||r.row.indexOf(c.code)!==-1||(r.sec&&r.sec.indexOf(s.num)!==-1));});"+
        "if(m){s.found=true;s.seats=m.seats;"+
        "window.B.onFound(c.name,c.code,s.num,m.seats);}});});"+
        "window.B.onDone(JSON.stringify(window.__yuC));})();";

    @SuppressLint({"SetJavaScriptEnabled","AddJavascriptInterface"})
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);setContentView(R.layout.activity_main);
        createChannel();setupWV();setupTabs();wv.loadUrl(SIS);
    }

    @SuppressLint({"SetJavaScriptEnabled","AddJavascriptInterface"})
    void setupWV(){
        wv=findViewById(R.id.webview);
        WebSettings s=wv.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
        s.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36");
        wv.addJavascriptInterface(new Bridge(),"B");
        wv.setWebViewClient(new WebViewClient(){
            @Override public void onPageStarted(WebView v,String u,Bitmap f){status("جاري التحميل...");}
            @Override public void onPageFinished(WebView v,String u){
                if(u.startsWith("file://"))return;
                status(monitoring?"يراقب ●":"SIS محمّل ✓");inject();}
            @Override public boolean shouldOverrideUrlLoading(WebResourceRequest r){
                return!r.getUrl().toString().contains("yu.edu.jo");}
        });
    }

    void inject(){
        String c=getSharedPreferences(PR,MODE_PRIVATE).getString("courses","[]");
        wv.evaluateJavascript("window.__yuC="+c+";",null);
        wv.evaluateJavascript(JS,null);
    }

    Runnable chk=new Runnable(){public void run(){
        if(!monitoring)return;
        if(!onCtrl)inject();
        h.postDelayed(this,interval*1000L);}};

    void start(){monitoring=true;h.removeCallbacks(chk);h.postDelayed(chk,interval*1000L);status("يراقب ●");}
    void stop(){monitoring=false;h.removeCallbacks(chk);status("متوقف");}

    void setupTabs(){
        TextView ts=findViewById(R.id.tab_sis),tc=findViewById(R.id.tab_ctrl);
        ts.setOnClickListener(v->{onCtrl=false;ts.setTextColor(getColor(R.color.blue));tc.setTextColor(getColor(R.color.muted));wv.loadUrl(SIS);});
        tc.setOnClickListener(v->{onCtrl=true;tc.setTextColor(getColor(R.color.blue));ts.setTextColor(getColor(R.color.muted));wv.loadUrl(CTRL);});
    }

    void status(String t){runOnUiThread(()->{TextView tv=findViewById(R.id.tv_status);if(tv!=null)tv.setText(t);});}

    void found(String name,String code,String sec,int seats){
        runOnUiThread(()->{ring();notif(name,code,sec,seats);alert(name,code,sec,seats);});
    }

    void ring(){
        try{Vibrator v=(Vibrator)getSystemService(VIBRATOR_SERVICE);
            if(v!=null&&v.hasVibrator()){long[]p={0,400,150,400,150,400};
                if(Build.VERSION.SDK_INT>=26)v.vibrate(VibrationEffect.createWaveform(p,-1));
                else v.vibrate(p,-1);}
        }catch(Exception e){}
        try{ToneGenerator t=new ToneGenerator(AudioManager.STREAM_RING,100);
            t.startTone(ToneGenerator.TONE_SUP_RINGTONE,800);
            h.postDelayed(()->t.startTone(ToneGenerator.TONE_SUP_RINGTONE,800),1200);
            h.postDelayed(()->t.startTone(ToneGenerator.TONE_SUP_RINGTONE,800),2400);
            h.postDelayed(t::release,4000);
        }catch(Exception e){}
    }

    void notif(String name,String code,String sec,int seats){
        Intent i=new Intent(this,MainActivity.class);i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi=PendingIntent.getActivity(this,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b=new NotificationCompat.Builder(this,CH)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("🎉 مقعد متاح! "+name)
            .setContentText("شعبة "+sec+" • "+seats+" مقاعد — سجّل الآن!")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true).setContentIntent(pi)
            .setVibrate(new long[]{0,300,200,300});
        try{NotificationManagerCompat.from(this).notify(nid++,b.build());}catch(SecurityException e){}
    }

    void alert(String name,String code,String sec,int seats){
        String js="(function(){var d=document.getElementById('__ya');if(d)d.remove();"+
            "d=document.createElement('div');d.id='__ya';"+
            "d.style.cssText='position:fixed;inset:0;background:rgba(0,0,0,.88);z-index:2147483647;display:flex;align-items:center;justify-content:center;font-family:Tahoma,sans-serif;direction:rtl;';"+
            "d.innerHTML='<div style="background:#0e1a2e;border:2px solid #00c853;border-radius:18px;padding:28px 22px;text-align:center;max-width:290px;width:90%;">"+
            "<style>@keyframes rng{from{transform:rotate(-18deg)}to{transform:rotate(18deg)}}</style>"+
            "<div style=\'font-size:50px;animation:rng .3s ease infinite alternate;\'>📲</div>"+
            "<h2 style=\'color:#00c853;font-size:17px;margin:10px 0 6px;\'>🎉 مقعد وجد!</h2>"+
            "<p style=\'color:#dce8f5;font-weight:700;font-size:14px;margin:4px 0;\'>"+name+" ("+code+")</p>"+
            "<p style=\'color:#2196f3;font-size:13px;margin-bottom:10px;\'>شعبة "+sec+" • "+seats+" مقاعد</p>"+
            "<p style=\'color:#4d6a8a;font-size:12px;margin-bottom:16px;\'>سجّل الآن قبل ما يمتلئ!</p>"+
            "<button onclick=\'document.getElementById(\'__ya\').remove()\' "+
            "style=\'background:#00a040;color:#000;border:none;border-radius:10px;padding:13px;font-size:14px;font-weight:800;width:100%;\'>✓ إغلاق</button>"+
            "</div>';document.body.appendChild(d);})();";
        wv.evaluateJavascript(js,null);
    }

    void createChannel(){
        NotificationChannel ch=new NotificationChannel(CH,"مراقب اليرموك",NotificationManager.IMPORTANCE_HIGH);
        ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
    }

    class Bridge{
        @JavascriptInterface public void onFound(String n,String c,String s,int seats){found(n,c,s,seats);}
        @JavascriptInterface public void onDone(String j){getSharedPreferences(PR,MODE_PRIVATE).edit().putString("courses",j).apply();}
        @JavascriptInterface public String getCourses(){return getSharedPreferences(PR,MODE_PRIVATE).getString("courses","[]");}
        @JavascriptInterface public void saveCourses(String j){getSharedPreferences(PR,MODE_PRIVATE).edit().putString("courses",j).apply();inject();}
        @JavascriptInterface public void setInterval(int s){interval=s;}
        @JavascriptInterface public void startMonitor(){runOnUiThread(()->start());}
        @JavascriptInterface public void stopMonitor(){runOnUiThread(()->stop());}
        @JavascriptInterface public boolean isMonitoring(){return monitoring;}
        @JavascriptInterface public void goToSIS(){runOnUiThread(()->{onCtrl=false;wv.loadUrl(SIS);
            TextView ts=findViewById(R.id.tab_sis),tc=findViewById(R.id.tab_ctrl);
            if(ts!=null)ts.setTextColor(getColor(R.color.blue));
            if(tc!=null)tc.setTextColor(getColor(R.color.muted));});}
    }

    @Override public void onBackPressed(){if(wv.canGoBack())wv.goBack();else super.onBackPressed();}
    @Override protected void onResume(){super.onResume();wv.onResume();}
    @Override protected void onPause(){super.onPause();wv.onPause();}
    @Override protected void onDestroy(){super.onDestroy();h.removeCallbacksAndMessages(null);}
}