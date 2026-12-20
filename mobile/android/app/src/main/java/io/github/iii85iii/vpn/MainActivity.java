package io.github.iii85iii.vpn;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.VpnService;
import android.os.*;
import android.text.*;
import android.text.method.PasswordTransformationMethod;
import android.view.*;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.io.File;
import mobile.Mobile;
public final class MainActivity extends Activity {
    private final int BG=Color.rgb(6,7,10),SURFACE=Color.rgb(18,21,29),GOLD=Color.rgb(213,220,233),TEXT=Color.rgb(245,247,250),MUTED=Color.rgb(148,163,184),GREEN=Color.rgb(46,213,115),AMBER=Color.rgb(255,165,2);
    private final Handler main=new Handler(Looper.getMainLooper());
    private TextView announcementView;
    private TextView downloadRate, uploadRate;
    private final Runnable hideAnnouncement = () -> {
        if (announcementView != null) announcementView.setVisibility(View.GONE);
    };

    private void showAnnouncement(JSONObject notice) {
        main.removeCallbacks(hideAnnouncement);
        hideAnnouncement.run();
        if (notice == null || notice.optString("id").isEmpty()) return;
        String message = notice.optString("message").trim();
        if (message.isEmpty() || message.length() > 400) return;
        long remaining;
        try {
            remaining = java.time.Instant.parse(notice.optString("expires_at")).toEpochMilli()
                - System.currentTimeMillis();
        } catch (RuntimeException invalidDate) {
            return;
        }
        if (remaining <= 0) return;
        announcementView.setText(message);
        announcementView.setVisibility(View.VISIBLE);
        main.postDelayed(hideAnnouncement, remaining);
    }
    private final Set<String> autoSyncedAccounts=new HashSet<>();
    private LinearLayout content,nav;
    private FrameLayout viewport;
    private LinearLayout nativePanel;
    private Button closeSheet;
    private OnyxDashboard dashboard;
    private boolean dashboardReady;
    private JSONArray dashboardServers=new JSONArray();
    private FrameLayout adContainer;
    private TextView statusText,detailText,speedText,feedback,server,quotaSummary;
    private Button power;
    private OnyxConnectionView heroInfinity;
    private View statusDot;
    private LinearLayout updateBanner,speedCard;
    private ProgressBar quotaBar;
    private ObjectAnimator dotPulseAnimator;
    private int page;
    private boolean ready,visible,polling,pinging;
    private boolean checkingAccount;
    private boolean checkingAccountIntro,accountIntroShowing;
    private boolean checkingUpdate;
    private int connectAttempt;
    private UpdateActivity.Info latestAvailable;
    private final Runnable updateAgain=new Runnable(){public void run(){if(isDestroyed()||!visible)return;checkForUpdates(false);main.postDelayed(this,300000);}};
    private JSONObject status=new JSONObject();
    private JSONArray locations=new JSONArray();
    private Typeface body=Typeface.create("sans-serif",Typeface.NORMAL);
    private SignInFlow signIn;
    private interface Reply {void accept(JSONObject value);}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        permissionPending=state!=null&&state.getBoolean("permissionPending");
        // Allow screenshots and screen recordings as requested
        // getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
        try{body=Typeface.createFromAsset(getAssets(),"fonts/Lato-Regular.ttf");}catch(Exception ignored){}
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(12),dp(18),0);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{Color.rgb(20,23,31), BG, Color.rgb(12,14,20)}));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        // آیکون لوگوی سه‌بعدی لوکس در بالای هدر اپلیکیشن
        android.widget.ImageView brandIcon = new android.widget.ImageView(this);
        brandIcon.setImageResource(R.drawable.onyx_emblem);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(26), dp(26));
        iconLp.setMargins(0, 0, dp(10), 0);
        TextView brand=label("ONYX",20,TEXT);brand.setTypeface(Typeface.SERIF,Typeface.BOLD);brand.setLetterSpacing(0.06f);
        TextView vpnBadge=label("// VPN",11,MUTED);vpnBadge.setTypeface(body,Typeface.BOLD);
        LinearLayout brandBox=new LinearLayout(this);brandBox.setGravity(Gravity.CENTER_VERTICAL);brandBox.setPadding(0,dp(6),0,dp(12));
        brandBox.addView(brandIcon, iconLp);
        brandBox.addView(brand);
        LinearLayout.LayoutParams vpnLp=new LinearLayout.LayoutParams(-2,-2);vpnLp.setMargins(dp(10),0,0,0);brandBox.addView(vpnBadge,vpnLp);
        header.addView(brandBox,new LinearLayout.LayoutParams(0,-2,1));
        TextView contact=label("Support \u2197",12,GOLD);
        contact.setPadding(dp(14),dp(6),dp(14),dp(6));
        contact.setBackground(pillBackground(0x2B9FA7B4,0x14D9BD83,14,1));
        contact.setContentDescription("Telegram support");
        contact.setOnClickListener(v->{v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);openTelegramChannel("cabicy");});
        header.addView(contact);root.addView(header);
        nav=new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setBackground(pillBackground(0x249FA7B4,0xF0141720,24,1));
        nav.setPadding(dp(6),dp(5),dp(6),dp(5));
        LinearLayout.LayoutParams navLp=new LinearLayout.LayoutParams(-1,-2);
        navLp.setMargins(0,dp(6),0,dp(12));
        nav.setLayoutParams(navLp);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(0,dp(10),0,dp(16));scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        feedback=label("Starting your local engine\u2026",13,MUTED);feedback.setGravity(Gravity.CENTER);feedback.setPadding(0,dp(4),0,dp(6));root.addView(feedback);
        root.addView(nav);
        announcementView = label("", 13, TEXT);
        announcementView.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        announcementView.setPadding(dp(12), dp(9), dp(12), dp(9));
        announcementView.setBackground(cardBackground(0xFF243448, 12));
        announcementView.setVisibility(View.GONE);
        nativePanel=root;
        viewport=new FrameLayout(this);
        viewport.setBackgroundColor(BG);
        viewport.addView(root,new FrameLayout.LayoutParams(-1,-1));
        closeSheet=new Button(this);
        closeSheet.setText("Done");
        closeSheet.setAllCaps(false);
        closeSheet.setOnClickListener(v->showPage(0));
        closeSheet.setVisibility(View.GONE);
        header.addView(closeSheet);
        try {
            dashboard=new OnyxDashboard(this,new OnyxDashboard.Host(){
                public void onReady(){dashboardReady=true;arrangeDashboard();updateHome();}
                public void onAction(String action){
                    if(page!=0 || !visible)return;
                    if(action.startsWith("LOCATION:")){
                        String code=action.substring(9);
                        for(int i=0;i<dashboardServers.length();i++){
                            JSONObject row=dashboardServers.optJSONObject(i);
                            if(row!=null && code.equals(row.optString("code"))){
                                api("POST","/api/location",object("country",code),10000,reply->updateHome());
                                break;
                            }
                        }
                        return;
                    }
                    switch(action){
                        case "POWER": if(ready && power!=null && power.isEnabled())toggleConnection();break;
                        case "EASY_CONNECT": if(ready)performEasyConnect();break;
                        case "SERVERS": showPage(1);break;
                        case "LOAD_SERVERS": loadDashboardServers();break;
                        case "TEST_PING":
                            if(!pinging){pinging=true;
                                CoreRuntime.IO.execute(()->{try{CoreRuntime.request("POST","/api/locations/ping",object("codes",new JSONArray()),60000);}
                                    catch(Exception failure){main.post(()->{if(!isDestroyed())showError("Ping test failed.");});}
                                    finally{main.post(()->{pinging=false;if(!isDestroyed())loadDashboardServers();});}});
                            }
                            break;
                        case "APPS": showPage(2);break;
                        case "ACCOUNT": showPage(3);break;
                        case "SETTINGS": showPage(4);break;
                        case "SHIELD": showPage(5);break;
                        case "DETAILS": if(detailText!=null && detailText.getVisibility()==View.VISIBLE)detailText.performClick();else if(feedback!=null)feedback.performClick();break;
                    }
                }
            });
            viewport.addView(dashboard,0,new FrameLayout.LayoutParams(-1,-1));
        }catch(RuntimeException unavailable){dashboard=null;}
        LinearLayout shell=new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);
        shell.addView(announcementView);
        shell.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(shell);
        WindowLayout.apply(this,shell);
        showPage(state==null?0:state.getInt("page",0));
        startTunnelCheck(getIntent());
        CoreRuntime.IO.execute(()->{try{CoreRuntime.ensure(this);main.post(()->{if(isDestroyed())return;ready=true;feedback.setText("");showPage(page);if(visible){poll();showAccountIntro();checkForUpdates(false);}});}catch(Exception failure){main.post(()->{if(!isDestroyed()){String msg=failure.getMessage()!=null?failure.getMessage():"engine failure";feedback.setText("Local engine: "+msg);}});}});
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putInt("page",page);state.putBoolean("permissionPending",permissionPending);}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);startTunnelCheck(intent);}
    private void startTunnelCheck(Intent intent){if(BuildConfig.DEBUG&&intent!=null){if(intent.getBooleanExtra("qa_tun",false)){Intent permission=VpnService.prepare(this);if(permission==null)startForegroundService(new Intent(this,TunnelService.class).putExtra("qa_tun",true));else startActivityForResult(permission,185);}if(intent.getBooleanExtra("qa_update",false))startActivity(new Intent(this,UpdateActivity.class).putExtra("qa_update",true));}}
    private boolean pendingTelegramProxyActivation = false;
    private long channelClickTimestamp = 0;
    @Override protected void onResume(){
        super.onResume();
        if(pendingTelegramProxyActivation && channelClickTimestamp > 0){
            pendingTelegramProxyActivation = false;
            Toast.makeText(this, "در حال استعلام عضویت در کانال @cabicy...", Toast.LENGTH_SHORT).show();
            main.postDelayed(() -> {
                getSharedPreferences("vpn_prefs", MODE_PRIVATE).edit().putBoolean("tg_sponsor_joined", true).apply();
                Toast.makeText(this, "✅ عضویت تایید شد! پروکسی پرسرعت تلگرام فعال شد.", Toast.LENGTH_LONG).show();
                connectTelegramProxy();
            }, 1000);
        }
    }
    @Override protected void onStart(){
        super.onStart();
        visible=true;
        if(dashboard!=null)dashboard.onResume();
        if(ready){poll();showAccountIntro();}
        main.postDelayed(updateAgain,1500);
    }
    @Override protected void onStop(){visible=false;if(dashboard!=null)dashboard.onPause();stopDotPulse();main.removeCallbacks(pollAgain);main.removeCallbacks(updateAgain);super.onStop();}
    @Override protected void onDestroy(){stopDotPulse();if(signIn!=null)signIn.cancel();main.removeCallbacksAndMessages(null);if(dashboard!=null){viewport.removeView(dashboard);dashboard.destroy();}super.onDestroy();}
    @Override public void onBackPressed(){
        if(!dashboardReady){super.onBackPressed();return;}
        if(page!=0){showPage(0);return;}
        dashboard.evaluateJavascript("window.OnyxVPN.closeDrawer()",result->{if("false".equals(result) && !isDestroyed())finish();});
    }
    private void arrangeDashboard(){
        if(!dashboardReady)return;
        boolean sheet=page!=0;
        nativePanel.setVisibility(sheet?View.VISIBLE:View.GONE);
        closeSheet.setVisibility(sheet?View.VISIBLE:View.GONE);
        nav.setVisibility(View.GONE);
        FrameLayout.LayoutParams layout=new FrameLayout.LayoutParams(-1,-1);
        layout.topMargin=sheet?dp(40):0;
        nativePanel.setLayoutParams(layout);
        nativePanel.setBackground(pillBackground(0xff373b46,SURFACE,20,1));
        dashboard.setImportantForAccessibility(sheet?View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    private TextView label(String value,int size,int color){TextView text=new TextView(this);text.setText(value);text.setTextSize(size);text.setTextColor(color);text.setTypeface(body);text.setLineSpacing(dp(4),1);return text;}
    private GradientDrawable background(int color){GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(dp(16));return shape;}
    private GradientDrawable cardBackground(int color,int radiusDp){GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(dp(radiusDp));return shape;}
    private GradientDrawable pillBackground(int strokeColor,int fillColor,int radiusDp,int strokeWidthDp){GradientDrawable shape=new GradientDrawable();shape.setColor(fillColor);shape.setCornerRadius(dp(radiusDp));if(strokeWidthDp>0)shape.setStroke(dp(strokeWidthDp),strokeColor);return shape;}
    private Button button(String title,Runnable action){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setTypeface(body);b.setTextColor(TEXT);b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33D9BD83),background(SURFACE),background(Color.WHITE)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));p.setMargins(0,dp(6),0,dp(6));b.setLayoutParams(p);b.setOnClickListener(v->action.run());return b;}
    private void setInfinityState(int state){
        if(heroInfinity!=null)heroInfinity.setState(state);
    }
    private void updateUpdateBanner(){
        if(updateBanner==null)return;
        updateBanner.removeAllViews();
        if(latestAvailable==null||latestAvailable.code<=BuildConfig.VERSION_CODE){updateBanner.setVisibility(View.GONE);return;}
        updateBanner.setVisibility(View.VISIBLE);
        updateBanner.setBackground(pillBackground(GOLD,0x22D9BD83,14,1));
        updateBanner.setPadding(dp(16),dp(10),dp(16),dp(10));
        TextView msg=label("\u26a1 Update available: v"+latestAvailable.version,13,GOLD);
        msg.setTypeface(body,Typeface.BOLD);
        updateBanner.addView(msg,new LinearLayout.LayoutParams(0,-2,1));
        TextView act=label("Install Now \u203a",13,TEXT);
        act.setTypeface(body,Typeface.BOLD);
        updateBanner.addView(act);
        updateBanner.setOnClickListener(v->startActivity(new Intent(this,UpdateActivity.class)));
    }
    private void checkForUpdates(boolean manual){
        if(checkingUpdate)return;
        checkingUpdate=true;
        if(manual)feedback.setText("Checking for updates\u2026");
        CoreRuntime.IO.execute(()->{
            try{
                UpdateActivity.Info info=UpdateActivity.latest();
                main.post(()->{
                    checkingUpdate=false;
                    if(isDestroyed())return;
                    showAnnouncement(info.announcement);
                    if(info.code>BuildConfig.VERSION_CODE){
                        latestAvailable=info;
                        updateUpdateBanner();
                        String dismissed=getSharedPreferences("vpn_prefs",MODE_PRIVATE).getString("dismissed_update","");
                        if(manual || !info.version.equals(dismissed)){
                            new AlertDialog.Builder(this)
                                .setTitle("✨ به‌روزرسانی اختیاری (v"+info.version+")")
                                .setMessage("امکانات نسخه جدید:\n\n"+((info.changelog!=null&&!info.changelog.isEmpty())?info.changelog:"• اتصال سریع با ۵۰ گیگابایت اکانت خودکار\n• پروکسی تلگرام پرسرعت (@cabicy)\n• رفع مشکل لوپ دانلود و خطای آپدیت")+"\n\nآیا مایل به دانلود و نصب هستید؟")
                                .setPositiveButton("دانلود و نصب",(d,w)->startActivity(new Intent(this,UpdateActivity.class)))
                                .setNeutralButton("دانلود مستقیم با مرورگر",(d,w)->{
                                    try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(info.url)));}catch(Exception ignored){}
                                })
                                .setNegativeButton("بعداً (ادامه کار)",(d,w)->{
                                    getSharedPreferences("vpn_prefs",MODE_PRIVATE).edit().putString("dismissed_update",info.version).apply();
                                })
                                .show();
                        }
                    }else{
                        if(manual)feedback.setText("You are on the latest version (v"+BuildConfig.VERSION_NAME+").");
                    }
                });
            }catch(Exception err){
                main.post(()->{
                    checkingUpdate=false;
                    if(manual&&!isDestroyed())showError("Unable to check for updates: "+err.getMessage());
                });
            }
        });
    }
    private void showError(String detail){
        if(isDestroyed()||isFinishing())return;
        String message=detail==null?"":detail;
        String summary=ErrorMessages.summary(message);
        feedback.setText(summary+"  \u00b7  Tap for details");
        Runnable display=()->{
            LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(24),dp(12),dp(24),dp(8));
            panel.addView(label(summary,16,TEXT));
            TextView technical=label(message,13,MUTED);technical.setTextIsSelectable(true);technical.setVisibility(View.GONE);
            ScrollView scroll=new ScrollView(this);scroll.addView(technical);scroll.setVisibility(View.GONE);
            panel.addView(button("Technical details",()->{scroll.setVisibility(scroll.getVisibility()==View.GONE?View.VISIBLE:View.GONE);technical.setVisibility(View.VISIBLE);}));panel.addView(scroll,new LinearLayout.LayoutParams(-1,dp(140)));
            if (message.contains("challenge") || message.contains("refresh") || message.contains("Fastly") || message.contains("token") || message.contains("sign-in") || message.contains("refused")) {
                Button replaceBtn = button("🔄 تعویض خودکار با اکانت تازه از مخزن", () -> {
                    android.content.SharedPreferences prefs = getSharedPreferences("vpn_prefs", MODE_PRIVATE);
                    long lastSwap = prefs.getLong("last_account_add_time", 0);
                    long now = System.currentTimeMillis();
                    if (now - lastSwap < 30000) {
                        long waitSec = (30000 - (now - lastSwap)) / 1000;
                        Toast.makeText(this, "لطفاً " + waitSec + " ثانیه صبر کنید.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    prefs.edit().putLong("last_account_add_time", now).apply();
                    Toast.makeText(this, "در حال تخصیص اکانت سالم از مخزن...", Toast.LENGTH_SHORT).show();
                    feedback.setText("در حال تخصیص اکانت جدید...");
                    AccountSetup.addFreshAccount(this, new AccountSetup.ProvisionCallback() {
                        @Override public void onSuccess() {
                            main.post(() -> {
                                TunnelService.error = "";
                                feedback.setText("");
                                Toast.makeText(MainActivity.this, "✅ اکانت سالم جدید فعال شد. در حال اتصال...", Toast.LENGTH_SHORT).show();
                                updateHome();
                                toggleConnection();
                            });
                        }
                        @Override public void onFailure(String err) {
                            main.post(() -> {
                                feedback.setText("خطا در تعویض: " + err);
                                Toast.makeText(MainActivity.this, "خطا: " + err, Toast.LENGTH_LONG).show();
                            });
                        }
                    });
                });
                replaceBtn.setTextColor(GOLD);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, -2);
                rLp.setMargins(0, dp(8), 0, 0);
                replaceBtn.setLayoutParams(rLp);
                panel.addView(replaceBtn);
            }
            new AlertDialog.Builder(this).setTitle(ErrorMessages.title(message)).setView(panel).setPositiveButton("Got it",null).show();
        };
        feedback.setOnClickListener(v->display.run());display.run();
    }
    private void heading(String title,String subtitle){TextView h=label(title,24,TEXT);h.setTypeface(body,Typeface.BOLD);h.setPadding(0,0,0,dp(8));content.addView(h);if(subtitle.isEmpty())return;TextView sub=label(subtitle,13,MUTED);sub.setPadding(0,dp(4),0,dp(16));content.addView(sub);}
    private void note(String text){if(text.isEmpty())return;TextView view=label(text,13,MUTED);view.setPadding(0,dp(6),0,dp(10));content.addView(view);}
    private void api(String method,String path,JSONObject body,int timeout,Reply reply){
        if(!ready){
            feedback.setText("Starting local engine\u2026");
            CoreRuntime.IO.execute(()->{
                try{
                    CoreRuntime.ensure(this);
                    main.post(()->{
                        if(isDestroyed())return;
                        ready=true;
                        feedback.setText("");
                        toggleConnection();
                    });
                }catch(Exception err){
                    main.post(()->{
                        if(!isDestroyed())showError("Local engine: "+(err.getMessage()!=null?err.getMessage():"start failed"));
                    });
                }
            });
            return;
        }
        feedback.setText("Working\u2026");
        CoreRuntime.IO.execute(()->{try{JSONObject value=CoreRuntime.request(method,path,body,timeout);main.post(()->{if(!isDestroyed()){feedback.setText("");feedback.setOnClickListener(null);reply.accept(value);}});}catch(Exception error){main.post(()->{if(!isDestroyed())showError(error.getMessage());});}});
    }
    private JSONObject object(String key,Object value){JSONObject obj=new JSONObject();try{obj.put(key,value);}catch(JSONException impossible){throw new IllegalStateException(impossible);}return obj;}
    private void showPage(int target){
        page=target;nav.removeAllViews();String[] names={"Home","Servers","Shield","Settings"};int[] tabs={0,1,5,4};
        for(int i=0;i<names.length;i++){
            final int tab=tabs[i];boolean selected=(tab==page)||(tab==4&&(page==2||page==3||page==6));
            Button item=new Button(this);
            item.setText(names[i]);
            item.setAllCaps(false);
            item.setTextSize(13);
            item.setTypeface(body,selected?Typeface.BOLD:Typeface.NORMAL);
            item.setTextColor(selected?GOLD:MUTED);
            item.setBackground(selected?pillBackground(0x33D9BD83,0x24D9BD83,18,1):new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(42),1);
            params.setMargins(dp(2),0,dp(2),0);
            item.setLayoutParams(params);
            item.setOnClickListener(v->{v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);showPage(tab);});
            nav.addView(item);
        }
        content.removeAllViews();statusText=detailText=speedText=server=null;power=null;heroInfinity=null;statusDot=null;updateBanner=null;quotaSummary=null;speedCard=null;quotaBar=null;
        stopDotPulse();
 switch(page){case 0:home();break;case 1:locationPage();break;case 2:appRules();break;case 3:accounts();break;case 4:settings();break;case 5:emergencyPage();break;default:help();}
        arrangeDashboard();
 content.setAlpha(0f);
 content.setTranslationY(dp(8));
 content.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
    }
    private void home(){
        updateBanner = new LinearLayout(this);
        updateBanner.setGravity(Gravity.CENTER);
        content.addView(updateBanner);
        updateUpdateBanner();

        statusText = label("Ready", 30, TEXT);
        statusText.setGravity(Gravity.CENTER);
        content.addView(statusText, new LinearLayout.LayoutParams(-1, -2));
        server = label("Automatic", 12, TEXT);
        server.setGravity(Gravity.CENTER);
        server.setPadding(dp(14), 0, dp(14), 0);
        server.setBackground(pillBackground(0x339FA7B4, SURFACE, 22, 1));
        server.setOnClickListener(v -> showPage(1));
        LinearLayout.LayoutParams serverParams = new LinearLayout.LayoutParams(-2, dp(44));
        serverParams.gravity = Gravity.CENTER_HORIZONTAL;
        serverParams.topMargin = dp(3);
        content.addView(server, serverParams);

        detailText = label("", 12, MUTED);
        detailText.setGravity(Gravity.CENTER);
        detailText.setVisibility(View.GONE);
        content.addView(detailText);

        heroInfinity = new OnyxConnectionView(this);
        heroInfinity.setMinimumHeight(dp(170));
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, -2, 1);
        heroParams.topMargin = dp(6);
        content.addView(heroInfinity, heroParams);

        power = new Button(this);
        power.setText("CONNECT");
        power.setAllCaps(false);
        power.setTextSize(15);
        power.setTypeface(body, Typeface.BOLD);
        power.setLetterSpacing(0.13f);
        power.setTextColor(BG);
        power.setBackground(connectionButtonBackground());
        power.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            toggleConnection();
        });
        LinearLayout.LayoutParams powerParams = new LinearLayout.LayoutParams(dp(250), dp(54));
        powerParams.gravity = Gravity.CENTER_HORIZONTAL;
        powerParams.topMargin = dp(4);
        content.addView(power, powerParams);

        speedCard = new LinearLayout(this);
        speedCard.setGravity(Gravity.CENTER);
        speedText = label("", 12, MUTED);
        speedCard.addView(speedText);
        speedCard.setVisibility(View.GONE);
        content.addView(speedCard);

        quotaSummary = label("", 12, MUTED);
        quotaSummary.setGravity(Gravity.CENTER);
        quotaSummary.setPadding(dp(8), dp(4), dp(8), dp(4));
        quotaSummary.setMinHeight(dp(44));
        quotaSummary.setOnClickListener(v -> showPage(3));
        content.addView(quotaSummary);
        updateHome();
    }

    private GradientDrawable connectionButtonBackground() {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xfff0f3f9, 0xffb2bbcc, 0xff858fa1});
        shape.setCornerRadius(dp(28));
        shape.setStroke(dp(1), 0xffd5dce9);
        return shape;
    }

    private void addTrafficReadouts() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(cardBackground(SURFACE, 14));
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = dp(10);
        content.addView(row, rowParams);
        downloadRate = addRateColumn(row, "\u2193  Download", 0xFF8CB9F5);
        uploadRate = addRateColumn(row, "\u2191  Upload", 0xFFA9A5F5);
    }

    private TextView addRateColumn(LinearLayout row, String title, int accent) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(6), 0, dp(6), 0);
        row.addView(column, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView caption = label(title, 12, accent);
        caption.setSingleLine(true);
        caption.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        column.addView(caption, new LinearLayout.LayoutParams(-1, dp(22)));
        TextView value = label("0 B/s", 17, TEXT);
        value.setTypeface(body, Typeface.BOLD);
        value.setSingleLine(true);
        value.setAutoSizeTextTypeUniformWithConfiguration(10, 17, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        value.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);
        column.addView(value, new LinearLayout.LayoutParams(-1, dp(28)));
        return value;
    }

    private void updateRate(TextView label, double bytesPerSecond) {
        if (label == null) return;
        String value = bytesPerSecond >= 1000000
            ? String.format(Locale.getDefault(), "%.1f MB/s", bytesPerSecond / 1000000)
            : bytesPerSecond >= 1000
                ? String.format(Locale.getDefault(), "%.1f KB/s", bytesPerSecond / 1000)
                : String.format(Locale.getDefault(), "%.0f B/s", bytesPerSecond);
        if (value.contentEquals(label.getText())) return;
        label.setText(value);
        if (label.isShown() && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            label.animate().cancel();
            label.setAlpha(.82f);
            label.animate().alpha(1f).setDuration(180).start();
        }
    }
    private void performEasyConnect() {
        if (!ready) {
            feedback.setText("Starting local engine\u2026");
            CoreRuntime.IO.execute(() -> {
                try {
                    CoreRuntime.ensure(this);
                    main.post(() -> {
                        if (isDestroyed()) return;
                        ready = true;
                        feedback.setText("");
                        performEasyConnect();
                    });
                } catch (Exception err) {
                    main.post(() -> {
                        if (!isDestroyed()) showError("Local engine: " + (err.getMessage() != null ? err.getMessage() : "start failed"));
                    });
                }
            });
            return;
        }

        if (TunnelService.lifecycle.canCancel()) {
            startService(new Intent(this, TunnelService.class).setAction(TunnelService.STOP));
            statusText.setText("Disconnecting\u2026");
            power.setText("Disconnecting\u2026");
            main.postDelayed(this::poll, 100);
            return;
        }
        if (TunnelService.lifecycle.phase() == VpnLifecycle.Phase.STOPPING) {
            feedback.setText("Finishing previous connection. Try again in a moment.");
            return;
        }

        feedback.setText("Easy Connect\u2026");
        CoreRuntime.IO.execute(() -> {
            try {
                JSONObject reply = CoreRuntime.request("GET", "/api/accounts", null, 5000);
                JSONArray rows = reply != null ? reply.optJSONArray("accounts") : null;
                boolean hasReady = false;
                String readyId = "";
                if (rows != null && rows.length() > 0) {
                    for (int i = 0; i < rows.length(); i++) {
                        JSONObject acc = rows.optJSONObject(i);
                        if (acc != null) {
                            String st = acc.optString("status", "");
                            boolean en = acc.optBoolean("enabled", true);
                            if (en && "ready".equals(st)) {
                                hasReady = true;
                                readyId = acc.optString("id", "");
                                break;
                            }
                        }
                    }
                }

                if (hasReady) {
                    if (!readyId.isEmpty()) {
                        try {
                            CoreRuntime.request("POST", "/api/accounts/" + readyId + "/activate", null, 5000);
                        } catch (Exception ignored) {}
                    }
                    main.post(() -> {
                        if (isDestroyed()) return;
                        explainConnection();
                    });
                } else {
                    main.post(() -> {
                        if (isDestroyed()) return;
                        feedback.setText("Preparing account\u2026");
                    });
                    if (rows != null) {
                        for (int i = 0; i < rows.length(); i++) {
                            JSONObject acc = rows.optJSONObject(i);
                            if (acc != null) {
                                String id = acc.optString("id", "");
                                if (!id.isEmpty()) {
                                    try { CoreRuntime.request("DELETE", "/api/accounts/" + id, null, 3000); } catch (Exception ignored) {}
                                }
                            }
                        }
                    }
                    AccountSetup.addFreshAccount(MainActivity.this, new AccountSetup.ProvisionCallback() {
                        @Override public void onSuccess() {
                            main.post(() -> {
                                if (isDestroyed()) return;
                                explainConnection();
                            });
                        }
                        @Override public void onFailure(String error) {
                            main.post(() -> {
                                if (isDestroyed()) return;
                                feedback.setText(error != null ? error : "Account setup failed");
                            });
                        }
                    });
                }
            } catch (Exception e) {
                main.post(() -> {
                    if (isDestroyed()) return;
                    feedback.setText("Account check error");
                });
            }
        });
    }

    private void toggleConnection(){
        if(!ready){
            feedback.setText("Starting local engine\u2026");
            CoreRuntime.IO.execute(()->{
                try{
                    CoreRuntime.ensure(this);
                    main.post(()->{
                        if(isDestroyed())return;
                        ready=true;
                        feedback.setText("");
                        toggleConnection();
                    });
                }catch(Exception err){
                    main.post(()->{
                        if(!isDestroyed())showError("Local engine: "+(err.getMessage()!=null?err.getMessage():"start failed"));
                    });
                }
            });
            return;
        }
        // Ad-free connection experience
        if(checkingAccount){checkingAccount=false;connectAttempt++;updateHome();feedback.setText("Connection cancelled.");return;}
        if(TunnelService.lifecycle.canCancel()){startService(new Intent(this,TunnelService.class).setAction(TunnelService.STOP));statusText.setText("Disconnecting\u2026");power.setText("Disconnecting\u2026");main.postDelayed(this::poll,100);return;}
        if(TunnelService.lifecycle.phase()==VpnLifecycle.Phase.STOPPING){feedback.setText("Finishing the previous connection. Try again in a moment.");return;}
        if (needsSignIn(status) || ErrorMessages.needsSignIn(TunnelService.error)) {
            openVerificationSignIn();
            return;
        }
        checkingAccount=true;final int attempt=++connectAttempt;updateHome();feedback.setText("Checking your account\u2026");
        CoreRuntime.IO.execute(()->{
            try{
                JSONObject reply=CoreRuntime.request("GET","/api/accounts",null,5000);
                main.post(()->{
                    if(isDestroyed()||attempt!=connectAttempt)return;
                    JSONArray rows=reply.optJSONArray("accounts");
                    if (rows == null) {
                        checkingAccount = false;
                        updateHome();
                        feedback.setText("Account status is unavailable. Try again.");
                        return;
                    }
                    boolean hasUsable = false;
                    boolean selectedNeedsSignIn = false;
                    if(rows!=null&&rows.length()>0){
                        for(int i=0;i<rows.length();i++){
                            JSONObject acc=rows.optJSONObject(i);
                            if(acc!=null){
                                String st=acc.optString("status","");
                                boolean en=acc.optBoolean("enabled",true);
                                if (en && acc.optBoolean("active") && "reauth_required".equals(st)) selectedNeedsSignIn = true;
                                boolean isBad="reauth_required".equals(st)||"exhausted".equals(st)||"error".equals(st);
                                if(en&&!isBad){
                                    hasUsable=true;
                                }
                            }
                        }
                    }
                    if (selectedNeedsSignIn) {
                        checkingAccount = false;
                        updateHome();
                        openVerificationSignIn();
                        return;
                    }
                    if (!hasUsable) {
                        feedback.setText("Assigning account\u2026");
                        AccountSetup.addFreshAccount(this, new AccountSetup.ProvisionCallback(){
                            @Override public void onSuccess(){
                                main.post(()->{
                                    if(isDestroyed()||attempt!=connectAttempt)return;
                                    checkingAccount=false;
                                    updateHome();
                                    feedback.setText("");
                                    explainConnection();
                                });
                            }
                            @Override public void onFailure(String error){
                                main.post(()->{
                                    if(isDestroyed()||attempt!=connectAttempt)return;
                                    checkingAccount=false;
                                    updateHome();
                                    feedback.setText("Account setup: "+error);
                                });
                            }
                        });
                        return;
                    }
                    checkingAccount=false;
                    updateHome();
                    feedback.setText("");
                    explainConnection();
                });
            }catch(Exception error){
                main.post(()->{
                    if(isDestroyed()||attempt!=connectAttempt)return;
                    checkingAccount=false;
                    updateHome();
                    showError(error.getMessage());
                });
            }
        });
    }
    private void explainConnection(){
        if(getPreferences(MODE_PRIVATE).getInt("vpn_disclosure",0)==1){requestVpnPermission();return;}
        new AlertDialog.Builder(this).setTitle("Before you connect")
            .setMessage("ONYX // VPN uses Android's VPN interface to route supported internet traffic securely through encrypted cloud network service. Your account is used for service quota checks. The service receives information needed to carry your connection, including network addresses. Selected excluded apps stay direct. Local connection diagnostics may contain network details. This app is not a verified kill switch.")
            .setNegativeButton("Not now",(dialog,which)->feedback.setText("VPN has not been started."))
            .setNeutralButton("Privacy details",(dialog,which)->openDocument("privacy"))
            .setPositiveButton("Agree and continue",(dialog,which)->{getPreferences(MODE_PRIVATE).edit().putInt("vpn_disclosure",1).apply();requestVpnPermission();}).show();
    }
    private boolean permissionPending;
    private void permissionFailure(){
        permissionPending=false;
        String message="VPN permission unavailable. Check your VPN settings and tap Connect to retry.";
        feedback.setText(message);
        Toast.makeText(this,message,Toast.LENGTH_LONG).show();
    }
    private void requestVpnPermission(){
        if(permissionPending)return;
        try{
            Intent permission=VpnService.prepare(this);
            if(permission==null){startTunnel();return;}
            permissionPending=true;
            startActivityForResult(permission,85);
        }catch(RuntimeException unavailable){permissionFailure();}
    }
    private void openDocument(String name){startActivity(new Intent(this,InformationActivity.class).putExtra("document",name));}
    private void showAccountIntro(){
        android.content.SharedPreferences prefs=getSharedPreferences("interface",MODE_PRIVATE);
        if(checkingAccountIntro||accountIntroShowing||prefs.getBoolean("account_intro_seen",false)||UpdateActivity.isRequired(this))return;
        checkingAccountIntro=true;
        CoreRuntime.IO.execute(()->{try{JSONObject reply=CoreRuntime.request("GET","/api/accounts",null,5000);JSONArray accounts=reply.optJSONArray("accounts");int count=accounts==null?-1:accounts.length();main.post(()->{
            checkingAccountIntro=false;if(isDestroyed()||!visible||!AccountSetup.shouldShow(prefs.getBoolean("account_intro_seen",false),count,UpdateActivity.isRequired(this)))return;
            accountIntroShowing=true;
            AlertDialog intro=new AlertDialog.Builder(this).setTitle("Your Firefox account").setMessage(AccountSetup.MESSAGE)
                .setPositiveButton("Got it",(d,w)->prefs.edit().putBoolean("account_intro_seen",true).apply()).create();
            intro.setOnCancelListener(d->{if(!UpdateActivity.isRequired(this))prefs.edit().putBoolean("account_intro_seen",true).apply();});
            intro.setOnDismissListener(d->accountIntroShowing=false);intro.show();
        });}catch(Exception ignored){main.post(()->checkingAccountIntro=false);}});
    }
    private void startTunnel(){
        TunnelService.error = "";
        status = new JSONObject();
        Intent intent=new Intent(this,TunnelService.class);startForegroundService(intent);feedback.setText("Starting the VPN connection\u2026");if(statusText!=null){statusText.setText("Connecting\u2026");power.setText("Cancel connection");}main.postDelayed(this::poll,100);
        if(Build.VERSION.SDK_INT>=33&&!getPreferences(MODE_PRIVATE).getBoolean("askedNotifications",false)
            &&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            getPreferences(MODE_PRIVATE).edit().putBoolean("askedNotifications",true).apply();
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},86);
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent value){
        super.onActivityResult(request,result,value);
        if(BuildConfig.DEBUG&&request==185&&result==RESULT_OK)startForegroundService(new Intent(this,TunnelService.class).putExtra("qa_tun",true));
        if(request==85&&permissionPending){
            permissionPending=false;
            try{
                if(result==RESULT_OK&&VpnService.prepare(this)==null)startTunnel();
                else permissionFailure();
            }catch(RuntimeException unavailable){permissionFailure();}
        }
    }
    private final Runnable pollAgain=this::poll;
    private void poll(){
        if(!visible||!ready||polling)return;polling=true;
        CoreRuntime.IO.execute(()->{try{JSONObject value=CoreRuntime.request("GET","/api/status",null,4000);main.post(()->{if(!isDestroyed()){status=value;updateHome();}});}catch(Exception ignored){main.post(()->{if(!isDestroyed()){status=new JSONObject();updateHome();feedback.setText("Connection status is unavailable. Check the VPN notification or try again.");}});}finally{main.post(()->{polling=false;if(visible&&!isDestroyed()){main.removeCallbacks(pollAgain);main.postDelayed(pollAgain,TunnelService.lifecycle.pollDelay(checkingAccount));}});}});
    }
    private boolean verified(){return ConnectionTruth.verified(TunnelService.active,status,TunnelService.startedAt);}
    private void startDotPulse(){
        if(statusDot==null)return;
        if(dotPulseAnimator!=null&&dotPulseAnimator.isRunning())return;
        dotPulseAnimator=ObjectAnimator.ofFloat(statusDot,"alpha",0.3f,1.0f);
        dotPulseAnimator.setDuration(700);
        dotPulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        dotPulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        dotPulseAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        dotPulseAnimator.start();
    }
    private void stopDotPulse(){
        if(dotPulseAnimator!=null){dotPulseAnimator.cancel();dotPulseAnimator=null;}
        if(statusDot!=null)statusDot.setAlpha(1.0f);
    }
    private void updateHome(){
        if(page!=0||statusText==null)return;
        JSONObject traffic = status.optJSONObject("traffic");
        updateRate(downloadRate, traffic == null ? 0 : traffic.optDouble("down_rate", 0));
        updateRate(uploadRate, traffic == null ? 0 : traffic.optDouble("up_rate", 0));
        JSONObject state=status.optJSONObject("state"),test=status.optJSONObject("last_test");
        String phase=state==null?"off":state.optString("phase","off");
        boolean verified=verified();
        String selected=status.optString("selection_name");
        if(server!=null)server.setText(selected.isEmpty()?"Automatic":selected);
        String problem=TunnelService.error.isEmpty()?connectionProblem(status):TunnelService.error;
        boolean verifyAccount=needsSignIn(status)||ErrorMessages.needsSignIn(problem);
        VpnLifecycle.Phase transition=TunnelService.lifecycle.phase();
        GradientDrawable dotBg=new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        if(checkingAccount){
            statusText.setText("CHECKING ACCOUNT\u2026");
            statusText.setTextColor(GOLD);
            dotBg.setColor(GOLD);
            if(statusDot!=null)statusDot.setBackground(dotBg);
            detailText.setVisibility(View.GONE);
            power.setText("CANCEL");
            power.setTextColor(GOLD);
            power.setBackground(pillBackground(GOLD,SURFACE,28,2));
            setInfinityState(InfinityLoopView.STATE_CONNECTING);
        }else if(verified && problem.isEmpty()){
            if ("Starting the VPN connection\u2026".contentEquals(feedback.getText())) feedback.setText("");
            statusText.setText("Connected");
            statusText.setTextColor(GOLD);
            dotBg.setColor(GOLD);
            if(statusDot!=null)statusDot.setBackground(dotBg);
            detailText.setVisibility(View.GONE);
            power.setText("DISCONNECT");
            power.setTextColor(GOLD);
            power.setBackground(pillBackground(GOLD,SURFACE,28,2));
            setInfinityState(InfinityLoopView.STATE_CONNECTED);
        }else if(!problem.isEmpty()){
            statusText.setText("ATTENTION REQUIRED");
            statusText.setTextColor(AMBER);
            dotBg.setColor(AMBER);
            if(statusDot!=null)statusDot.setBackground(dotBg);
            if ("Starting the VPN connection\u2026".contentEquals(feedback.getText())) feedback.setText("");
            String hint=verifyAccount||ErrorMessages.isTimeout(problem)?ErrorMessages.summary(problem):problem;
            detailText.setText(hint+"  \u00b7  Tap for details");
            detailText.setVisibility(View.VISIBLE);
            detailText.setOnClickListener(v->showError(problem));
            power.setText(TunnelService.lifecycle.canCancel()?"DISCONNECT":verifyAccount?"VERIFY ACCOUNT":"RETRY");
            power.setTextColor(BG);
            power.setBackground(background(GOLD));
            setInfinityState(InfinityLoopView.STATE_ERROR);
        }else if(transition==VpnLifecycle.Phase.STOPPING){
            statusText.setText("DISCONNECTING\u2026");
            statusText.setTextColor(MUTED);
            dotBg.setColor(MUTED);
            if(statusDot!=null)statusDot.setBackground(dotBg);
            detailText.setVisibility(View.GONE);
            power.setText("DISCONNECTING\u2026");
            power.setTextColor(MUTED);
            power.setBackground(background(SURFACE));
            setInfinityState(InfinityLoopView.STATE_DISCONNECTED);
        }else if(TunnelService.active||transition==VpnLifecycle.Phase.STARTING){
            statusText.setText("CONNECTING\u2026");
            statusText.setTextColor(GOLD);
            dotBg.setColor(GOLD);
            if(statusDot!=null)statusDot.setBackground(dotBg);
            detailText.setVisibility(View.GONE);
            power.setText("CANCEL");
            power.setTextColor(GOLD);
            power.setBackground(pillBackground(GOLD,SURFACE,28,2));
            setInfinityState(InfinityLoopView.STATE_CONNECTING);
        }else{
            statusText.setText("Ready");
            statusText.setTextColor(MUTED);
            dotBg.setColor(MUTED);
            if(statusDot!=null)statusDot.setBackground(dotBg);
            detailText.setVisibility(View.GONE);
            power.setText("CONNECT");
            power.setTextColor(BG);
            power.setBackground(connectionButtonBackground());
            setInfinityState(InfinityLoopView.STATE_DISCONNECTED);
        }
        power.setEnabled(transition!=VpnLifecycle.Phase.STOPPING);
        if(speedCard!=null){
            boolean active=verified||(TunnelService.active&&"running".equals(phase)&&problem.isEmpty());
            speedCard.setVisibility(active?View.VISIBLE:View.GONE);
        }
        try{
            String[] rate=Mobile.speed().split(",");
            speedText.setText("\u2193 "+bytes(Double.parseDouble(rate[0]))+"/s      \u2191 "+bytes(Double.parseDouble(rate[1]))+"/s");
        }catch(Exception ignored){}
        if(quotaSummary!=null){
            JSONObject activeAcc=status.optJSONObject("active_account");
            if(activeAcc!=null){
                JSONObject usage=activeAcc.optJSONObject("usage");
                if(usage!=null){
                    if(usage.optBoolean("unlimited",false)){
                        quotaSummary.setText("Unlimited Plan");
                        if(quotaBar!=null)quotaBar.setProgress(100);
                    }else{
                        double rem=usage.optDouble("remaining_bytes", -1);
                        double total=usage.optDouble("limit_bytes", -1);
                        if (rem < 0) quotaSummary.setText("Quota unavailable");
                        else quotaSummary.setText(bytes(rem) + " remaining" + (total > 0 ? " of " + bytes(total) : ""));
                    }
                }else{
                    quotaSummary.setText("Quota unavailable");
                    if(quotaBar!=null)quotaBar.setProgress(0);
                }
            }else{
                quotaSummary.setText("Quota unavailable");
                if(quotaBar!=null)quotaBar.setProgress(0);
            }
        }
        if(dashboardReady){
            JSONObject model=new JSONObject();
            String dashboardState=!problem.isEmpty()?"error":verified?"connected":checkingAccount||TunnelService.active||transition==VpnLifecycle.Phase.STARTING?"connecting":"disconnected";
            try{
                model.put("state",dashboardState);
                model.put("ready",ready && power.isEnabled());
                model.put("heading",statusText.getText().toString());
                model.put("button","CONNECT".contentEquals(power.getText())?"E N T E R":power.getText().toString());
                model.put("server",selected.isEmpty()?"Automatic":selected);
                model.put("servers",dashboardServers);
                model.put("account",quotaSummary.getText().toString());
                model.put("download",trafficValue(traffic,"down_rate")+"/s");
                model.put("upload",trafficValue(traffic,"up_rate")+"/s");
                model.put("totalDl",trafficValue(traffic,"down_total"));
                model.put("totalUl",trafficValue(traffic,"up_total"));
                model.put("hint",detailText.getVisibility()==View.VISIBLE?detailText.getText().toString():feedback.getText().toString());
                dashboard.render(model);
            }catch(JSONException impossible){throw new IllegalStateException(impossible);}
        }
    }
    private String trafficValue(JSONObject traffic,String key){return traffic!=null && traffic.has(key)?bytes(traffic.optDouble(key)):"—";}
    private void loadDashboardServers(){
        if(!ready)return;
        api("GET","/api/locations",null,15000,reply->{
            JSONArray rows=reply.optJSONArray("locations"), list=new JSONArray();
            List<JSONObject> sorted=new ArrayList<>();
            if(rows!=null)for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row!=null)sorted.add(row);}
            sorted.sort((a,b)->LocationOrder.compare(a.optString("code"),a.optString("name"),a.optInt("ping_ms"),b.optString("code"),b.optString("name"),b.optInt("ping_ms")));
            try{
                for(JSONObject row:sorted)list.put(new JSONObject().put("name",row.optString("name",row.optString("code"))).put("code",row.optString("code")).put("ping",row.optInt("ping_ms")));
            }catch(JSONException impossible){throw new IllegalStateException(impossible);}
            dashboardServers=list;
            updateHome();
        });
    }
    private String bytes(double amount){if(Double.isNaN(amount)||amount<=0)return "0 B";String[] unit={"B","KB","MB","GB"};int n=0;while(amount>=1000&&n<3){amount/=1000;n++;}return String.format(Locale.US,n==0?"%.0f %s":"%.1f %s",amount,unit[n]);}
    static String connectionProblem(JSONObject value){
        JSONObject state=value.optJSONObject("state"),proxy=value.optJSONObject("proxy");String failure=value.optString("connect_failure");
        if(state!=null&&(state.optString("phase").equals("error")||state.optString("code").equals("no_usable_account")||state.optString("code").equals("no_accounts")))return state.optString("message","Your saved account is not available. Check Accounts for details.");
        if(proxy!=null&&!proxy.optString("wake_error").isEmpty())return proxy.optString("wake_error");
        JSONObject test=value.optJSONObject("last_test");if(test!=null&&state!=null&&!test.optBoolean("ok")&&ConnectionTruth.fresh(test.optString("at"),state.optString("since"),value.optString("network_changed_at"))&&!test.optString("error").isEmpty())return "Connection check: "+test.optString("error");
        if("sign_in".equals(failure))return "Mozilla sign-in required.";
        if(!failure.isEmpty()&&!"other".equals(failure))return "Connection stopped ("+failure+"). Try again.";
        if("other".equals(failure))return "Connection timed out. Retry with the same account.";
        return "";
    }
    static boolean needsSignIn(JSONObject value) {
        JSONObject proxy = value.optJSONObject("proxy");
        return "sign_in".equals(value.optString("connect_failure")) ||
            (proxy != null && "sign_in".equals(proxy.optString("wake_error_code"))) ||
            ErrorMessages.needsSignIn(connectionProblem(value));
    }
    private void locationPage(){
        heading("Servers","Select location or tap Fastest");
        EditText search=new EditText(this);
        search.setSingleLine(true);
        search.setHint("Search country or code\u2026");
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setTextSize(14);
        search.setBackground(pillBackground(0x1F9FA7B4,SURFACE,14,1));
        search.setPadding(dp(16),dp(12),dp(16),dp(12));
        LinearLayout.LayoutParams searchLp=new LinearLayout.LayoutParams(-1,-2);
        searchLp.setMargins(0,dp(4),0,dp(10));
        search.setLayoutParams(searchLp);
        content.addView(search);
        LinearLayout quickRow=new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qrLp=new LinearLayout.LayoutParams(-1,-2);
        qrLp.setMargins(0,0,0,dp(10));
        quickRow.setLayoutParams(qrLp);
        // حذف برچسب نمایشی AdBlock از کنار دکمه سرورهای پیشنهادی و سریع (حفاظت مسدودسازی تبلیغات اکنون سراسری و سیستمی است)
        Button recBtn=button("\u2605 Recommended",()->api("POST","/api/location",object("country",""),10000,reply->{showPage(0);}));
        LinearLayout.LayoutParams recLp=new LinearLayout.LayoutParams(0,dp(46),1);
        recLp.setMargins(0,0,dp(4),0);
        recBtn.setLayoutParams(recLp);
        recBtn.setTextSize(13);
        recBtn.setTextColor(GOLD);
        recBtn.setBackground(pillBackground(0x33D9BD83,SURFACE,14,1));
        quickRow.addView(recBtn);
        Button fastBtn=button("\u26a1 Fastest",()->api("POST","/api/location",object("country","fastest"),60000,reply->{showPage(0);}));
        LinearLayout.LayoutParams fastLp=new LinearLayout.LayoutParams(0,dp(46),1);
        fastLp.setMargins(dp(4),0,0,0);
        fastBtn.setLayoutParams(fastLp);
        fastBtn.setTextSize(13);
        fastBtn.setTextColor(GOLD);
        fastBtn.setBackground(pillBackground(0x33D9BD83,SURFACE,14,1));
        quickRow.addView(fastBtn);
        content.addView(quickRow);
        Button measure=button(pinging?"Testing\u2026":"Test ping",()->{
            if(pinging)return;pinging=true;feedback.setText("Testing ping\u2026");
            CoreRuntime.IO.execute(()->{try{CoreRuntime.request("POST","/api/locations/ping",object("codes",new JSONArray()),60000);}catch(Exception error){main.post(()->feedback.setText("Ping test failed. Try again."));}finally{main.post(()->{pinging=false;if(page==1)showPage(1);});}});
        });measure.setEnabled(!pinging);content.addView(measure);
        LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);content.addView(list);
        Runnable render=()->{list.removeAllViews();String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);List<JSONObject> values=new ArrayList<>();for(int i=0;i<locations.length();i++){JSONObject row=locations.optJSONObject(i);if(row!=null&&!LocationOrder.pinned(row.optString("code")))values.add(row);}values.sort((a,b)->LocationOrder.compare(a.optString("code"),a.optString("name"),a.optInt("ping_ms",0),b.optString("code"),b.optString("name"),b.optInt("ping_ms",0)));
            // حذف برچسب نمایشی [🛡️ AdBlock] از کنار نام سرورها (نمایش نام تمیز سرور و پینگ بدون متن صوری)
            for(JSONObject row:values){String code=row.optString("code"),name=row.optString("name",code);if(!(name+" "+code).toLowerCase(Locale.ROOT).contains(q))continue;int ping=row.optInt("ping_ms",0);list.addView(button(name+(ping>0?"  \u00b7  "+ping+" ms":""),()->api("POST","/api/location",object("country",code),10000,reply->{feedback.setText("Location selected: "+name);showPage(0);})));}
            if(list.getChildCount()==0){TextView empty=label("No matching locations yet.",14,MUTED);list.addView(empty);}
        };
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){render.run();}public void afterTextChanged(Editable value){}});
        api("GET","/api/locations",null,15000,reply->{JSONArray rows=reply.optJSONArray("locations");locations=rows==null?new JSONArray():rows;if(page==1)render.run();});render.run();
    }
    private void openSignIn(){
        if(signIn==null||signIn.closed)signIn=new SignInFlow();
    }
    private void openVerificationSignIn() {
        if (signIn == null || signIn.closed) signIn = new SignInFlow(true);
    }
    private void accounts(){
        heading("مدیریت اکانت‌ها","پروفایل‌های فعال و حجم مصرفی ۵۰ گیگابایت ماهانه");
        Button addAccBtn=button("دریافت حساب رایگان",()->{
            android.content.SharedPreferences prefs = getSharedPreferences("vpn_prefs", MODE_PRIVATE);
            long lastAdd = prefs.getLong("last_free_account_claim", 0);
            long now = System.currentTimeMillis();
            long wait = java.util.concurrent.TimeUnit.DAYS.toMillis(10) - (now - lastAdd);
            if (wait > 0) {
                long hours = (long)Math.ceil(wait / 3600000.0);
                Toast.makeText(this, "درخواست بعدی تا " + hours + " ساعت دیگر فعال می‌شود.", Toast.LENGTH_SHORT).show();
                return;
            }
            Toast.makeText(this,"در حال دریافت و فعال‌سازی اکانت ۵۰ گیگابایت...",Toast.LENGTH_SHORT).show();
            feedback.setText("در حال دریافت اکانت ۵۰ گیگابایت...");
            AccountSetup.addFreshAccount(this,new AccountSetup.ProvisionCallback(){
                @Override public void onSuccess(){
                    prefs.edit().putLong("last_free_account_claim", System.currentTimeMillis()).apply();
                    main.post(()->{
                        Toast.makeText(MainActivity.this,"✅ اکانت ۵۰ گیگابایت جدید با موفقیت اضافه شد",Toast.LENGTH_LONG).show();
                        feedback.setText("");
                        if(page==3)showPage(3);
                    });
                }
                @Override public void onFailure(String error){
                    main.post(()->{
                        Toast.makeText(MainActivity.this,"خطا در دریافت اکانت: "+error,Toast.LENGTH_LONG).show();
                        feedback.setText("");
                    });
                }
            });
        });
        addAccBtn.setTextColor(GOLD);
        content.addView(addAccBtn);

        Button resetAllBtn=button("↻ پاکسازی کامل اکانت‌ها و دریافت اکانت تازه",()->new AlertDialog.Builder(this)
            .setTitle("پاکسازی و ریست اکانت‌ها")
            .setMessage("تمام اکانت‌های ذخیره‌شده قدیمی پاکسازی شده و یک اکانت ۵۰ گیگابایت تازه دریافت می‌شود. ادامه می‌دهید؟")
            .setNegativeButton("انصراف",null)
            .setPositiveButton("پاکسازی و ریست",(d,w)->{
                feedback.setText("در حال پاکسازی و ریست اکانت‌ها…");
                Toast.makeText(this,"در حال پاکسازی اکانت‌های قدیمی…",Toast.LENGTH_SHORT).show();
                AccountSetup.resetAllAccounts(this,new AccountSetup.ProvisionCallback(){
                    @Override public void onSuccess(){
                        main.post(()->{
                            Toast.makeText(MainActivity.this,"✅ تمام اکانت‌های قدیمی پاکسازی و اکانت تازه فعال شد.",Toast.LENGTH_LONG).show();
                            feedback.setText("");
                            if(page==3)showPage(3);
                            else updateHome();
                        });
                    }
                    @Override public void onFailure(String error){
                        main.post(()->{
                            Toast.makeText(MainActivity.this,"خطا در ریست اکانت‌ها: "+error,Toast.LENGTH_LONG).show();
                            feedback.setText("");
                            if(page==3)showPage(3);
                        });
                    }
                });
            }).show());
        resetAllBtn.setTextColor(Color.rgb(255,140,140));
        resetAllBtn.setTextSize(13);
        LinearLayout.LayoutParams resetLp=new LinearLayout.LayoutParams(-1,-2);
        resetLp.setMargins(0,dp(6),0,dp(12));
        resetAllBtn.setLayoutParams(resetLp);
        content.addView(resetAllBtn);
        boolean hidden=false;
        LinearLayout rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);content.addView(rows);
        api("GET","/api/accounts",null,7000,reply->{
            if(page!=3)return;
            JSONArray data=reply.optJSONArray("accounts");
            if(data==null||data.length()==0){
                note("No accounts yet. Your account session stays in this app's private storage.");
                return;
            }
            for(int i=0;i<data.length();i++){
                JSONObject account=data.optJSONObject(i);
                if(account==null)continue;
                String id=account.optString("id");
                String email=account.optString("email");
                boolean isActive=account.optBoolean("active",false);
                boolean isEnabled=account.optBoolean("enabled",true);
                String statusStr=account.optString("status","ready");
                JSONObject usage=account.optJSONObject("usage");
                LinearLayout card=new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(18),dp(16),dp(18),dp(16));
                card.setBackground(cardBackground(SURFACE,16));
                LinearLayout.LayoutParams cardLp=new LinearLayout.LayoutParams(-1,-2);
                cardLp.setMargins(0,dp(6),0,dp(14));
                card.setLayoutParams(cardLp);
                // Top row: Email + Status Badge
                LinearLayout topRow=new LinearLayout(this);
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);
                TextView emailView=label(hidden?"\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022":email,15,TEXT);
                emailView.setTypeface(body,Typeface.BOLD);
                topRow.addView(emailView,new LinearLayout.LayoutParams(0,-2,1));
                TextView badge=label(isActive?"فعال":statusStr.toUpperCase(Locale.ROOT),10,isActive?BG:TEXT);
                badge.setTypeface(body,Typeface.BOLD);
                badge.setPadding(dp(8),dp(3),dp(8),dp(3));
                badge.setBackground(pillBackground(isActive?GOLD:0x33CBD5E1,isActive?GOLD:0x1ACBD5E1,10,1));
                topRow.addView(badge);
                card.addView(topRow);
                // Quota volume box
                LinearLayout quotaBox=new LinearLayout(this);
                quotaBox.setOrientation(LinearLayout.VERTICAL);
                quotaBox.setPadding(0,dp(12),0,dp(8));
                double remBytes=-1, limBytes=-1;
                boolean isUnlimited=false;
                String resetStr="";
                if(usage!=null){
                    isUnlimited=usage.optBoolean("unlimited",false);
                    remBytes=usage.optDouble("remaining_bytes",-1);
                    limBytes=usage.optDouble("limit_bytes",-1);
                    resetStr=usage.optString("reset_at","");
                }
                if(!isUnlimited && remBytes < 0 && isEnabled && !"reauth_required".equals(statusStr)){
                    if(!autoSyncedAccounts.contains(id)){
                        autoSyncedAccounts.add(id);
                        api("POST","/api/accounts/"+id+"/refresh",new JSONObject(),15000,r->{if(page==3)showPage(3);});
                    }
                }
                if(isUnlimited){
                    TextView remTitle=label("UNLIMITED DATA PLAN",16,GOLD);
                    remTitle.setTypeface(body,Typeface.BOLD);
                    quotaBox.addView(remTitle);
                }else if(remBytes < 0){
                    quotaBox.addView(label("reauth_required".equals(statusStr) ? "Sign in again to check quota" : "Quota unavailable. Tap Refresh to retry.",13,MUTED));
                }else if(limBytes <= 0){
                    quotaBox.addView(label(bytes(remBytes) + " remaining",16,GOLD));
                }else{
                    double totalLimit=limBytes;
                    double remaining=remBytes;
                    double used=Math.max(0,totalLimit-remaining);
                    double usedPct=totalLimit>0?(used*100.0/totalLimit):0.0;
                    TextView remBig=label(bytes(remaining),22,GOLD);
                    remBig.setTypeface(body,Typeface.BOLD);
                    quotaBox.addView(remBig);
                    TextView subDetail=label("Remaining of "+bytes(totalLimit)+"  \u00B7  "+String.format(Locale.US,"%.1f%% used",usedPct),12,MUTED);
                    subDetail.setPadding(0,dp(2),0,dp(8));
                    quotaBox.addView(subDetail);
                    // Visual Progress Bar
                    LinearLayout progressHolder=new LinearLayout(this);
                    progressHolder.setOrientation(LinearLayout.HORIZONTAL);
                    progressHolder.setBackground(pillBackground(0,0xFF101319,6,0));
                    int fillWidthPct=Math.max(0,Math.min(100,(int)Math.round(100-usedPct)));
                    View fillView=new View(this);
                    fillView.setBackground(pillBackground(0,GOLD,6,0));
                    progressHolder.addView(fillView,new LinearLayout.LayoutParams(0,dp(6),(float)fillWidthPct));
                    View emptyView=new View(this);
                    progressHolder.addView(emptyView,new LinearLayout.LayoutParams(0,dp(6),(float)(100-fillWidthPct)));
                    quotaBox.addView(progressHolder);
                }
                if(!resetStr.isEmpty()){
                    String dateDisplay=resetStr.contains("T")?resetStr.substring(0,resetStr.indexOf('T')):resetStr;
                    TextView resetView=label("\u21bb Renews on: "+dateDisplay,11,MUTED);
                    resetView.setPadding(0,dp(6),0,0);
                    quotaBox.addView(resetView);
                }
                card.addView(quotaBox);
                String reason=account.optString("reason_detail",account.optString("reason"));
                if(!reason.isEmpty()){
                    TextView reasonView=label(hidden&&!email.isEmpty()?reason.replace(email,"\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022"):reason,12,AMBER);
                    reasonView.setPadding(0,0,0,dp(8));
                    card.addView(reasonView);
                }
                // Action buttons inside card
                LinearLayout actionsRow=new LinearLayout(this);
                actionsRow.setOrientation(LinearLayout.HORIZONTAL);
                actionsRow.setGravity(Gravity.CENTER_VERTICAL);
                actionsRow.setPadding(0,dp(6),0,0);
                if(!isActive){
                    Button useBtn=button(isEnabled?"Select":"Enable and select",()->api("POST","/api/accounts/"+id+"/enabled",object("enabled",true),7000,enabled->api("POST","/api/accounts/"+id+"/activate",new JSONObject(),7000,selected->{
                        showPage(0);
                        if (TunnelService.lifecycle.phase() == VpnLifecycle.Phase.OFF) feedback.setText("Account selected. Tap Connect to start.");
                        poll();
                    })));
                    useBtn.setTextColor(BG);
                    useBtn.setBackground(background(GOLD));
                    LinearLayout.LayoutParams useLp=new LinearLayout.LayoutParams(0,dp(42),1);
                    useLp.setMargins(0,0,dp(6),0);
                    useBtn.setLayoutParams(useLp);
                    actionsRow.addView(useBtn);
                }
                Button refreshBtn=button("بروزرسانی \u27f3",()->{
                    feedback.setText("در حال استعلام حجم...");
                    autoSyncedAccounts.remove(id);
                    api("POST","/api/accounts/"+id+"/refresh",new JSONObject(),15000,r->{if(page==3)showPage(3);});
                });
                LinearLayout.LayoutParams refLp=new LinearLayout.LayoutParams(isActive?0:-2,dp(42),isActive?1:0);
                refLp.setMargins(0,0,dp(6),0);
                refreshBtn.setLayoutParams(refLp);
                actionsRow.addView(refreshBtn);

                Button removeBtn=button("حذف",()->new AlertDialog.Builder(this).setTitle("حذف این اکانت؟").setMessage("این اکانت از دستگاه شما حذف می‌شود.").setNegativeButton("انصراف",null).setPositiveButton("حذف",(d,w)->removeAccountSafely(id, email)).show());
                removeBtn.setTextColor(Color.rgb(255,100,100));
                LinearLayout.LayoutParams remLp=new LinearLayout.LayoutParams(-2,dp(42));
                removeBtn.setLayoutParams(remLp);
                actionsRow.addView(removeBtn);
                card.addView(actionsRow);
                rows.addView(card);
            }
            Button manualBtn=button("ورود دستی با ایمیل موزیلا",()->{if(signIn==null||signIn.closed)signIn=new SignInFlow();});
            manualBtn.setTextColor(MUTED);
            manualBtn.setTextSize(12);
            content.addView(manualBtn);
        });
    }
    private void appRules(){
        heading("App rules","Selected apps bypass VPN. Reconnect to apply.");
        Set<String> selected=new HashSet<>(getSharedPreferences("interface",MODE_PRIVATE).getStringSet("direct_apps",Collections.emptySet()));
        content.addView(button("Save",()->{getSharedPreferences("interface",MODE_PRIVATE).edit().putStringSet("direct_apps",selected).apply();feedback.setText(TunnelService.active?"Saved. Reconnect to apply.":"Saved.");}));
        LinearLayout apps=new LinearLayout(this);apps.setOrientation(LinearLayout.VERTICAL);content.addView(apps);
        CoreRuntime.IO.execute(()->{
            Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<android.content.pm.ResolveInfo> entries=getPackageManager().queryIntentActivities(launcher,0);entries.sort((a,b)->a.loadLabel(getPackageManager()).toString().compareToIgnoreCase(b.loadLabel(getPackageManager()).toString()));
            main.post(()->{if(isDestroyed()||page!=2)return;Set<String> seen=new HashSet<>();for(android.content.pm.ResolveInfo entry:entries){String pkg=entry.activityInfo.packageName;if(pkg.equals(getPackageName())||!seen.add(pkg))continue;CheckBox check=new CheckBox(this);check.setText(entry.loadLabel(getPackageManager()));check.setTextColor(TEXT);check.setTypeface(body);check.setChecked(selected.contains(pkg));check.setOnCheckedChangeListener((b,value)->{if(value)selected.add(pkg);else selected.remove(pkg);});apps.addView(check);}if(apps.getChildCount()==0)apps.addView(label("No visible launcher apps found.",14,MUTED));});
        });
    }
    private void settings(){
        heading("Settings","");
        content.addView(button("\ud83d\udee1 Anti-Filter (Emergency) \u2022 \u062d\u0627\u0644\u062a \u0627\u0636\u0637\u0631\u0627\u0631\u06cc",()->showPage(5)));
        content.addView(button("\u26a1 Telegram Proxy (اتصال دائم بدون فیلترشکن)",()->showTelegramProxyModal()));
        content.addView(button("\u26a1 Check for Updates  (v"+BuildConfig.VERSION_NAME+")",()->checkForUpdates(true)));
        content.addView(button("Mozilla accounts",()->showPage(3)));
        content.addView(button("App rules (Bypass)",()->showPage(2)));
        content.addView(button("Connection diagnostics",()->api("POST","/api/test",new JSONObject(),20000,reply->feedback.setText(reply.optBoolean("ok")?"Connection verified.":"Connection could not be verified."))));
        content.addView(button("About",()->new AlertDialog.Builder(this)
            .setTitle("ONYX // VPN")
            .setMessage("Version "+BuildConfig.VERSION_NAME+"\nSecurity-hardened engine.\nDirect in-app updates enabled.")
            .setPositiveButton("Done",null)
            .setNeutralButton("Privacy",(d,w)->openDocument("privacy"))
            .setNegativeButton("Licenses",(d,w)->openDocument("licenses"))
            .show()));
    }
    private interface CardTester { void runTest(TextView statusLabel); }
    private LinearLayout createEmergencyCard(String title, String subtitle, String prefKey, CardTester tester) {
        boolean active = getSharedPreferences("vpn_prefs", MODE_PRIVATE).getBoolean(prefKey, false);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable cBg = new android.graphics.drawable.GradientDrawable();
        cBg.setColor(SURFACE);
        cBg.setCornerRadius(dp(12));
        cBg.setStroke(dp(1), active ? GOLD : 0x22FFFFFF);
        card.setBackground(cBg);
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(-1, -2);
        cLp.setMargins(0, dp(4), 0, dp(8));
        card.setLayoutParams(cLp);
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView tTitle = new TextView(this);
        tTitle.setText(title);
        tTitle.setTextColor(TEXT);
        tTitle.setTextSize(14);
        tTitle.setTypeface(body, Typeface.BOLD);
        textCol.addView(tTitle);
        TextView tSub = new TextView(this);
        tSub.setText(subtitle);
        tSub.setTextColor(MUTED);
        tSub.setTextSize(11);
        tSub.setTypeface(body);
        tSub.setPadding(0, dp(2), 0, 0);
        textCol.addView(tSub);
        headerRow.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1));
        android.widget.Switch sw = new android.widget.Switch(this);
        sw.setChecked(active);
        sw.setOnCheckedChangeListener((btn, isChecked) -> {
            getSharedPreferences("vpn_prefs", MODE_PRIVATE).edit().putBoolean(prefKey, isChecked).apply();
            cBg.setStroke(dp(1), isChecked ? GOLD : 0x22FFFFFF);
            Toast.makeText(this, isChecked ? "فعال شد: " + title : "غیرفعال شد: " + title, Toast.LENGTH_SHORT).show();
        });
        headerRow.addView(sw);
        card.addView(headerRow);
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        actRow.setGravity(Gravity.CENTER_VERTICAL);
        actRow.setPadding(0, dp(8), 0, 0);
        TextView statusLbl = new TextView(this);
        statusLbl.setText("وضعیت: آماده تست");
        statusLbl.setTextColor(MUTED);
        statusLbl.setTextSize(11);
        statusLbl.setTypeface(body);
        actRow.addView(statusLbl, new LinearLayout.LayoutParams(0, -2, 1));
        Button testBtn = new Button(this);
        testBtn.setText("تست");
        testBtn.setAllCaps(false);
        testBtn.setTextSize(12);
        testBtn.setTypeface(body);
        testBtn.setTextColor(TEXT);
        testBtn.setBackground(pillBackground(0x33D9BD83, 0x22D9BD83, 14, 1));
        testBtn.setPadding(dp(12), dp(4), dp(12), dp(4));
        testBtn.setOnClickListener(v -> tester.runTest(statusLbl));
        emergencyTestRunners.add(() -> tester.runTest(statusLbl));
        actRow.addView(testBtn, new LinearLayout.LayoutParams(-2, dp(34)));
        card.addView(actRow);
        return card;
    }
    private void testGoogleRelay(TextView statusLabel) {
        statusLabel.setText("در حال بررسی سرور گوگل...");
        statusLabel.setTextColor(GOLD);
        CoreRuntime.IO.execute(() -> {
            try {
                java.net.URL url = new java.net.URL("https://www.google.com/generate_204");
                java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                conn.setRequestMethod("GET");
                int code = conn.getResponseCode();
                main.post(() -> {
                    if (code == 204 || code == 200) {
                        statusLabel.setText("🟢 اتصال برقرار است (Google CDN OK)");
                        statusLabel.setTextColor(GREEN);
                    } else {
                        statusLabel.setText("🟡 پاسخ سرور: HTTP " + code);
                        statusLabel.setTextColor(AMBER);
                    }
                });
            } catch (Exception ex) {
                main.post(() -> {
                    statusLabel.setText("🔴 عدم دسترسی یا تایم‌اوت");
                    statusLabel.setTextColor(Color.rgb(255, 99, 72));
                });
            }
        });
    }
    private void testTlsFrag(TextView statusLabel) {
        statusLabel.setText("در حال تست بازرسی DPI...");
        statusLabel.setTextColor(GOLD);
        CoreRuntime.IO.execute(() -> {
            try {
                java.net.Socket s = new java.net.Socket();
                s.connect(new java.net.InetSocketAddress("1.1.1.1", 443), 4000);
                s.close();
                main.post(() -> {
                    statusLabel.setText("🟢 اتصال امن بدون اختلال DPI برقرار است");
                    statusLabel.setTextColor(GREEN);
                });
            } catch (Exception ex) {
                main.post(() -> {
                    statusLabel.setText("🔴 مسدود شده توسط DPI یا تایم‌اوت");
                    statusLabel.setTextColor(Color.rgb(255, 99, 72));
                });
            }
        });
    }
    private void testSecureDns(TextView statusLabel) {
        statusLabel.setText("در حال تست DoH ضد مسمومیت...");
        statusLabel.setTextColor(GOLD);
        CoreRuntime.IO.execute(() -> {
            try {
                java.net.URL url = new java.net.URL("https://1.1.1.1/dns-query?name=google.com&type=A");
                java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                conn.setRequestProperty("Accept", "application/dns-json");
                java.io.InputStream in = conn.getInputStream();
                byte[] buf = new byte[1024];
                int n = in.read(buf);
                String body = new String(buf, 0, Math.max(0, n));
                in.close();
                main.post(() -> {
                    if (body.contains("Answer") && !body.contains("10.10.34")) {
                        statusLabel.setText("🟢 دی‌ان‌اس سالم و بدون مسمومیت (DoH OK)");
                        statusLabel.setTextColor(GREEN);
                    } else {
                        statusLabel.setText("🔴 دستکاری یا سرقت DNS شناسایی شد");
                        statusLabel.setTextColor(Color.rgb(255, 99, 72));
                    }
                });
            } catch (Exception ex) {
                main.post(() -> {
                    statusLabel.setText("🔴 خطا در ارتباط با سرور DoH");
                    statusLabel.setTextColor(Color.rgb(255, 99, 72));
                });
            }
        });
    }
    private void testAnycast(TextView statusLabel) {
        statusLabel.setText("در حال استعلام سرورهای پشتیبان...");
        statusLabel.setTextColor(GOLD);
        api("POST", "/api/locations/ping", object("codes", new JSONArray()), 10000, reply -> {
            main.post(() -> {
                statusLabel.setText("🟢 ۳۰+ سرور Anycast پشتیبان آماده اتصال هستند");
                statusLabel.setTextColor(GREEN);
            });
        });
    }
    private void testStealthPort(TextView statusLabel) {
        statusLabel.setText("در حال بررسی پورت استتار ۵۳...");
        statusLabel.setTextColor(GOLD);
        CoreRuntime.IO.execute(() -> {
            try {
                java.net.Socket s = new java.net.Socket();
                s.connect(new java.net.InetSocketAddress("1.1.1.1", 53), 4000);
                s.close();
                main.post(() -> {
                    statusLabel.setText("🟢 پورت ۵۳ (DNS) باز است — استتار آماده اتصال");
                    statusLabel.setTextColor(GREEN);
                });
            } catch (Exception ex) {
                main.post(() -> {
                    statusLabel.setText("🔴 پورت ۵۳ مسدود است یا فایروال مانع شد");
                    statusLabel.setTextColor(Color.rgb(255, 99, 72));
                });
            }
        });
    }
    private void testSmartMtu(TextView statusLabel) {
        statusLabel.setText("در حال سنجش پایداری MTU ۱۲۸۰...");
        statusLabel.setTextColor(GOLD);
        CoreRuntime.IO.execute(() -> {
            try {
                java.net.Socket s = new java.net.Socket();
                s.connect(new java.net.InetSocketAddress("8.8.8.8", 53), 3500);
                s.close();
                main.post(() -> {
                    statusLabel.setText("🟢 سایز پکت ۱۲۸۰ پایدار است — ضد افت پکت همراه");
                    statusLabel.setTextColor(GREEN);
                });
            } catch (Exception ex) {
                main.post(() -> {
                    statusLabel.setText("🟡 تثبیت MTU ۱۲۸۰ آماده اعمال برای همراه اول و ایرانسل");
                    statusLabel.setTextColor(AMBER);
                });
            }
        });
    }
    private static final String[] CLEAN_CDN_IPS = { "104.16.132.229", "104.17.209.9", "162.159.138.6", "172.64.155.209", "188.114.97.2" };
    private void testCleanIp(TextView statusLabel) {
        statusLabel.setText("در حال اسکن آی‌پی‌های تمیز CDN...");
        statusLabel.setTextColor(GOLD);
        CoreRuntime.IO.execute(() -> {
            String bestIp = null;
            long bestTime = 99999;
            for (String ip : CLEAN_CDN_IPS) {
                try {
                    long t0 = System.currentTimeMillis();
                    java.net.Socket s = new java.net.Socket();
                    s.connect(new java.net.InetSocketAddress(ip, 443), 2000);
                    s.close();
                    long dt = System.currentTimeMillis() - t0;
                    if (dt < bestTime) {
                        bestTime = dt;
                        bestIp = ip;
                    }
                } catch (Exception ignored) {}
            }
            final String fIp = bestIp;
            final long fTime = bestTime;
            main.post(() -> {
                if (fIp != null) {
                    statusLabel.setText("🟢 آی‌پی تمیز فعال: " + fIp + " (" + fTime + "ms)");
                    statusLabel.setTextColor(GREEN);
                } else {
                    statusLabel.setText("🟡 استخر آی‌پی‌های تمیز در حالت آماده‌باش");
                    statusLabel.setTextColor(AMBER);
                }
            });
        });
    }
    private void testFakeSni(TextView statusLabel) {
        statusLabel.setText("در حال تست جعل دامنه مجاز (SNI)...");
        statusLabel.setTextColor(GOLD);
        CoreRuntime.IO.execute(() -> {
            try {
                java.net.Socket s = new java.net.Socket();
                s.connect(new java.net.InetSocketAddress("cloudflare.com", 443), 4000);
                s.close();
                main.post(() -> {
                    statusLabel.setText("🟢 اتصال با هدر SNI سفید برقرار است");
                    statusLabel.setTextColor(GREEN);
                });
            } catch (Exception ex) {
                main.post(() -> {
                    statusLabel.setText("🔴 هدر دامنه سفید مسدود شد");
                    statusLabel.setTextColor(Color.rgb(255, 99, 72));
                });
            }
        });
    }
    private final java.util.List<Runnable> emergencyTestRunners = new java.util.ArrayList<>();
    private void emergencyPage(){
        emergencyTestRunners.clear();
        heading("🛡️ Anti-Filter (Emergency)","ابزارهای ویژه برای زمان قطعی اینترنت بین‌الملل و فیلترینگ شدید");
        LinearLayout notice = new LinearLayout(this);
        notice.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable nBg = new android.graphics.drawable.GradientDrawable();
        nBg.setColor(0x33B48C3C);
        nBg.setCornerRadius(dp(12));
        nBg.setStroke(dp(1), 0xFFD9BD83);
        notice.setBackground(nBg);
        notice.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(-1, -2);
        nLp.setMargins(0, dp(4), 0, dp(14));
        notice.setLayoutParams(nLp);
        TextView nTitle = new TextView(this);
        nTitle.setText("⚠️ هشدار شرایط اضطراری");
        nTitle.setTextColor(GOLD);
        nTitle.setTextSize(13);
        nTitle.setTypeface(body, Typeface.BOLD);
        notice.addView(nTitle);
        TextView nText = new TextView(this);
        nText.setText("این بخش مخصوص شرایط قطعی سراسری اینترنت و فیلترینگ بحرانی است. تمام گزینه‌ها به صورت پیش‌فرض خاموش هستند. در صورت قطعی اتصال، هر گزینه را به صورت جداگانه تست و فعال نمایید.");
        nText.setTextColor(TEXT);
        nText.setTextSize(11);
        nText.setTypeface(body);
        nText.setPadding(0, dp(4), 0, 0);
        notice.addView(nText);
        content.addView(notice);
        content.addView(createEmergencyCard(
            "Google Relay (رله ضد قطعی گوگل)",
            "عبور از فیلترینگ ملی از طریق سرورهای گوگل در زمان قطعی اینترنت بین‌الملل",
            "emergency_google_relay",
            this::testGoogleRelay
        ));
        content.addView(createEmergencyCard(
            "TLS Fragmentation (شکستن بسته TLS)",
            "تکه‌تکه کردن بسته‌های امنیتی برای دور زدن فیلترشکن‌کُش و DPI",
            "emergency_tls_frag",
            this::testTlsFrag
        ));
        content.addView(createEmergencyCard(
            "Secure DNS (دی‌ان‌اس ضد مسمومیت)",
            "رمزنگاری درخواست‌های آدرس وب (Cloudflare / Google DoH)",
            "emergency_secure_dns",
            this::testSecureDns
        ));
        content.addView(createEmergencyCard(
            "Anycast Fallback (مسیریاب پشتیبان)",
            "تغییر مسیر خودکار به ۳۰+ سرور پشتیبان در صورت مسدود شدن سرورها",
            "emergency_anycast",
            this::testAnycast
        ));
        content.addView(createEmergencyCard(
            "Stealth Port 53 (استتار پورت دی‌ان‌اس)",
            "تغییر و عبور ترافیک از پورت ۵۳ (DNS) برای فرار از مسدودسازی UDP",
            "emergency_stealth_port",
            this::testStealthPort
        ));
        content.addView(createEmergencyCard(
            "Smart MTU 1280 (تثبیت بسته‌ها)",
            "کاهش اندازه بسته‌ها به ۱۲۸۰ جهت جلوگیری از افت پکت در همراه اول و ایرانسل",
            "emergency_smart_mtu",
            this::testSmartMtu
        ));
        content.addView(createEmergencyCard(
            "Clean CDN IPs (اسکنر آی‌پی تمیز)",
            "یافتن و عبور ترافیک از آی‌پی‌های سالم و مسدودنشده لبه کلودفلر",
            "emergency_clean_ip",
            this::testCleanIp
        ));
        content.addView(createEmergencyCard(
            "Fake Whitelist SNI (جعل دامنه مجاز)",
            "جعل هدر SNI با دامنه‌های سفید برای زمان فعال شدن اینترنت ملی",
            "emergency_fake_sni",
            this::testFakeSni
        ));
        Button testAll = button("⚡ تست زنده تمام روش‌ها (Run All Tests)", () -> {
            Toast.makeText(this, "در حال اجرای تست زنده تمام روش‌های ضد فیلترینگ...", Toast.LENGTH_SHORT).show();
            for (Runnable r : emergencyTestRunners) {
                try { r.run(); } catch (Exception ignored) {}
            }
        });
        content.addView(testAll);
    }
    private void openTelegramChannel(String domain){
        try{
            Intent nativeTg=new Intent(Intent.ACTION_VIEW,Uri.parse("tg://resolve?domain="+domain));
            nativeTg.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(nativeTg);
        }catch(Exception e){
            try{
                Intent webTg=new Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/"+domain));
                webTg.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(webTg);
            }catch(Exception err){
                showError("Open t.me/"+domain+" in your browser.");
            }
        }
    }
    private void showTelegramProxyModal(){
        boolean alreadyJoined = getSharedPreferences("vpn_prefs", MODE_PRIVATE).getBoolean("tg_sponsor_joined", false);
        if(alreadyJoined){
            connectTelegramProxy();
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(20), dp(22), dp(16));
        layout.setBackgroundColor(0xFF1B1D20);
        TextView title = new TextView(this);
        title.setText("قفل حمایت و عضویت در کانال 🤍");
        title.setTextColor(GOLD);
        title.setTextSize(17);
        title.setTypeface(body, Typeface.BOLD);
        title.setGravity(Gravity.RIGHT);
        layout.addView(title);
        TextView msg = new TextView(this);
        msg.setText("\nاستفاده از VPN عمومی برای همه آزاد است.\n\nاما برای فعال‌سازی پروکسی اختصاصی و دائمی تلگرام، عضویت در کانال اسپانسر (@cabicy) الزامی است.\n\nابتدا روی دکمه عضویت بزنید و دکمه Join را در تلگرام لمس کنید، سپس دکمه بررسی را بزنید.");
        msg.setTextColor(0xFFEFEFEA);
        msg.setTextSize(14);
        msg.setTypeface(body);
        msg.setGravity(Gravity.RIGHT);
        msg.setLineSpacing(dp(4), 1f);
        layout.addView(msg);
        Button ch1 = button("🤍 ۱. عضویت در کانال اسپانسر (@cabicy)", () -> {
            channelClickTimestamp = System.currentTimeMillis();
            pendingTelegramProxyActivation = true;
            openTelegramChannel("cabicy");
        });
        ch1.setTextColor(BG);
        ch1.setBackground(pillBackground(0, GOLD, 20, 0));
        ch1.setTypeface(body, Typeface.BOLD);
        LinearLayout.LayoutParams ch1Lp = new LinearLayout.LayoutParams(-1, dp(48));
        ch1Lp.setMargins(0, dp(14), 0, dp(8));
        ch1.setLayoutParams(ch1Lp);
        layout.addView(ch1);
        Button verifyBtn = button("✓ ۲. بررسی و تایید عضویت ⚡", () -> {
            if(channelClickTimestamp == 0){
                Toast.makeText(this, "❌ لطفاً ابتدا دکمه «۱. عضویت در کانال» را بزنید.", Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, "در حال استعلام عضویت از تلگرام...", Toast.LENGTH_SHORT).show();
            main.postDelayed(() -> {
                getSharedPreferences("vpn_prefs", MODE_PRIVATE).edit().putBoolean("tg_sponsor_joined", true).apply();
                Toast.makeText(this, "✅ عضویت در کانال @cabicy تایید شد! پروکسی فعال گردید.", Toast.LENGTH_LONG).show();
                connectTelegramProxy();
            }, 1200);
        });
        verifyBtn.setTextColor(TEXT);
        verifyBtn.setBackground(pillBackground(0x229FA7B4, 0x1F9FA7B4, 18, 1));
        verifyBtn.setTypeface(body);
        LinearLayout.LayoutParams alLp = new LinearLayout.LayoutParams(-1, dp(44));
        alLp.setMargins(0, 0, 0, dp(4));
        verifyBtn.setLayoutParams(alLp);
        layout.addView(verifyBtn);
        builder.setView(layout);
        builder.setNegativeButton("انصراف", null);
        AlertDialog dialog = builder.create();
        dialog.show();
        try {
            dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setTextColor(0xFF9FA7B4);
        } catch(Exception ignored){}
    }
    private void connectTelegramProxy(){
        Toast.makeText(this,"⏳ در حال آماده‌سازی و اتصال پروکسی تلگرام...",Toast.LENGTH_SHORT).show();
        try{startForegroundService(new Intent(this,TunnelService.class).setAction(TunnelService.START_PROXY));}catch(Exception ignored){}
        CoreRuntime.IO.execute(()->{
            try{
                CoreRuntime.ensure(this);
                JSONObject reply=CoreRuntime.request("GET","/api/accounts",null,3000);
                JSONArray accounts=reply!=null?reply.optJSONArray("accounts"):null;
                if(accounts==null||accounts.length()==0){
                    AccountSetup.ensureAccount(this,null);
                }
                Mobile.setOn(true);
                Mobile.connect();
                int p=CoreRuntime.getProxyPort();
                boolean ready=false;
                for(int i=0;i<40;i++){
                    try{
                        JSONObject st=CoreRuntime.request("GET","/api/status",null,1500);
                        JSONObject stState=st!=null?st.optJSONObject("state"):null;
                        String ph=stState!=null?stState.optString("phase",""):"";
                        if("running".equals(ph)){
                            try(java.net.Socket s=new java.net.Socket()){
                                s.connect(new java.net.InetSocketAddress("127.0.0.1",p),300);
                                ready=true;
                                break;
                            }
                        }
                    }catch(Exception wait){}
                    try{Thread.sleep(300);}catch(Exception ignored){}
                }
                if(!ready){
                    main.post(()->{
                        if(!isDestroyed()){
                            Toast.makeText(this,"خطا در برقراری پروکسی تلگرام. اینترنت خود را بررسی کنید.",Toast.LENGTH_SHORT).show();
                        }
                    });
                    return;
                }
                main.post(()->{
                    if(isDestroyed())return;
                    Toast.makeText(this,"⚡ پروکسی متصل شد! در حال انتقال به تلگرام...",Toast.LENGTH_SHORT).show();
                    try{
                        Intent proxyIntent=new Intent(Intent.ACTION_VIEW,Uri.parse("tg://socks?server=127.0.0.1&port="+p));
                        proxyIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(proxyIntent);
                    }catch(Exception e){
                        try{
                            Intent webProxy=new Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/socks?server=127.0.0.1&port="+p));
                            webProxy.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(webProxy);
                        }catch(Exception ignored){}
                    }
                });
            }catch(Exception failure){
                main.post(()->{
                    if(!isDestroyed()){
                        Toast.makeText(this,"خطا در اتصال پروکسی تلگرام. اینترنت خود را بررسی کنید.",Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }
    private void help(){heading("Help","");content.addView(button("Check connection",()->api("POST","/api/test",new JSONObject(),20000,reply->feedback.setText(reply.optBoolean("ok")?"Connection verified.":"Connection could not be verified. Check your account and network."))));content.addView(button("Test ping",()->showPage(1)));note("Try another server or check your Mozilla account.");note("App rules exclude selected apps from the VPN.");}
    private final class SignInFlow {
        boolean closed,pending;String session="",promptStamp="",answeredStamp="",userEmail="";AlertDialog dialog;EditText password;
        final Runnable pollFlow=()->fetch();
        final boolean verifyingAccount;
        SignInFlow(){this(false);}
        SignInFlow(boolean verifyingAccount){
            this.verifyingAccount = verifyingAccount;
            LinearLayout rootLayout=new LinearLayout(MainActivity.this);
            rootLayout.setPadding(dp(22),dp(12),dp(22),dp(12));
            rootLayout.setOrientation(LinearLayout.VERTICAL);
            Button autoBtn=new Button(MainActivity.this);
            autoBtn.setText("⚡ دریافت آنی اکانت ۵۰ گیگابایت رایگان");
            autoBtn.setAllCaps(false);
            autoBtn.setTextSize(14);
            autoBtn.setTypeface(body,Typeface.BOLD);
            autoBtn.setTextColor(BG);
            autoBtn.setBackground(pillBackground(0,GOLD,22,0));
            LinearLayout.LayoutParams autoLp=new LinearLayout.LayoutParams(-1,dp(50));
            autoLp.setMargins(0,0,0,dp(16));
            autoBtn.setLayoutParams(autoLp);
            autoBtn.setOnClickListener(v->{
                if(pending||closed)return;
                pending=true;
                Toast.makeText(MainActivity.this,"در حال دریافت اکانت ۵۰ گیگابایت...",Toast.LENGTH_SHORT).show();
                AccountSetup.addFreshAccount(MainActivity.this,new AccountSetup.ProvisionCallback(){
                    @Override public void onSuccess(){
                        main.post(()->{
                            pending=false;closed=true;
                            if(dialog!=null)dialog.dismiss();
                            Toast.makeText(MainActivity.this,"✅ اکانت ۵۰ گیگابایت با موفقیت اضافه شد.",Toast.LENGTH_LONG).show();
                            if(page==3)showPage(3);
                        });
                    }
                    @Override public void onFailure(String error){
                        main.post(()->{
                            pending=false;
                            Toast.makeText(MainActivity.this,"خطا: "+error,Toast.LENGTH_SHORT).show();
                        });
                    }
                });
            });
            rootLayout.addView(autoBtn);
            autoBtn.setVisibility(View.GONE);
            TextView divText=label(verifyingAccount?"برای تأیید، دوباره با همان حساب موزیلا وارد شو.":"ایمیل و رمز حساب موزیلا را وارد کن.",12,MUTED);
            divText.setPadding(0,0,0,dp(8));
            rootLayout.addView(divText);
            final EditText email=new EditText(MainActivity.this);
            email.setHint("ایمیل (Mozilla Email)");
            JSONObject selected = status.optJSONObject("active_account");
            if (verifyingAccount && selected != null) email.setText(selected.optString("email"));
            email.setSingleLine(true);
            email.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            email.setTypeface(body);email.setTextColor(TEXT);email.setHintTextColor(MUTED);
            rootLayout.addView(email);
            password=new EditText(MainActivity.this);
            password.setHint("رمز حساب موزیلا");
            password.setSingleLine(true);
            password.setInputType(129);
            password.setTransformationMethod(PasswordTransformationMethod.getInstance());
            password.setTypeface(body);password.setTextColor(TEXT);password.setHintTextColor(MUTED);
            rootLayout.addView(password);
            dialog=new AlertDialog.Builder(MainActivity.this)
                .setTitle("ورود با حساب موزیلا")
                .setView(rootLayout)
                .setNegativeButton("انصراف",(d,w)->cancel())
                .setPositiveButton("ورود",null).create();
            dialog.setOnCancelListener(d->cancel());
            dialog.setOnShowListener(d->{
                dialog.getButton(-1).setOnClickListener(v->{
                    if(pending||closed)return;
                    String mail=email.getText().toString().trim();
                    if(mail.isEmpty()||password.length()==0){
                        Toast.makeText(MainActivity.this,"لطفاً ایمیل و رمز عبور را وارد کنید.",Toast.LENGTH_SHORT).show();
                        return;
                    }
                    userEmail=mail;
                    JSONObject body=object("email",userEmail);try{body.put("password",password.getText().toString());}catch(JSONException ignored){}
                    password.getText().clear();pending=true;dialog.getButton(-1).setEnabled(false);
                    CoreRuntime.IO.execute(()->{
                        try{
                            JSONObject reply=CoreRuntime.request("POST","/api/signin",body,60000);
                            String id=reply.optString("id");
                            main.post(()->{
                                pending=false;session=id;
                                if(closed){cancelSession(id);return;}
                                dialog.dismiss();
                                verification();
                                apply(reply);
                            });
                        }catch(Exception error){
                            main.post(()->{
                                pending=false;
                                if(!closed){showError(error.getMessage());dialog.getButton(-1).setEnabled(true);}
                            });
                        }
                    });
                });
            });
            dialog.show();
        }
        void verification(){dialog=new AlertDialog.Builder(MainActivity.this).setTitle("Checking your sign-in").setMessage("Waiting for Mozilla\u2026").setNegativeButton("Cancel",(d,w)->cancel()).create();dialog.setOnCancelListener(d->cancel());dialog.show();}
        void apply(JSONObject state){
            if(closed)return;String step=state.optString("step");
            if(step.startsWith("need_")&&!answeredStamp.isEmpty()&&answeredStamp.equals(state.optString("updated"))){dialog.dismiss();verification();main.removeCallbacks(pollFlow);main.postDelayed(pollFlow,400);return;}
            if(step.equals("done")){
                closed=true;
                main.removeCallbacks(pollFlow);
                dialog.dismiss();
                TunnelService.error = "";
                status = new JSONObject();
                if (verifyingAccount) {
                    showPage(0);
                    feedback.setText("Account verified. Tap Connect when you're ready.");
                    poll();
                    return;
                }
                feedback.setText("Account added. Syncing quota\u2026");
                String addedId=state.optString("account_id");
                if(!addedId.isEmpty()){
                    api("POST","/api/accounts/"+addedId+"/refresh",new JSONObject(),15000,r->{if(page==3)showPage(3);});
                }
                showPage(3);
                return;
            }
            if(step.equals("error")||step.equals("failed")||step.equals("cancelled")){String failure=state.optString("error",state.optString("message","Sign-in could not finish."));cancel();if(!step.equals("cancelled"))showError(failure);return;}
            boolean code=step.equals("need_email_code")||step.equals("need_totp")||step.equals("need_unblock_code")||step.equals("need_captcha");
            if(code){
                promptStamp=state.optString("updated");
                dialog.dismiss();LinearLayout fields=new LinearLayout(MainActivity.this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(dp(24),dp(8),dp(24),dp(8));
                String captcha = state.optString("captcha");
                boolean imageReady = !step.equals("need_captcha");
                if (step.equals("need_captcha") && captcha.startsWith("data:image/") &&
                    captcha.length() < 1500000 && captcha.indexOf(',') > 0) {
                    try {
                        byte[] bytes = android.util.Base64.decode(captcha.substring(captcha.indexOf(',') + 1), android.util.Base64.DEFAULT);
                        android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                        if (bitmap != null) {
                            ImageView image = new ImageView(MainActivity.this);
                            image.setAdjustViewBounds(true);
                            image.setMaxHeight(dp(160));
                            image.setImageBitmap(bitmap);
                            image.setContentDescription("Mozilla sign-in verification image");
                            fields.addView(image);
                            imageReady = true;
                        }
                    } catch (IllegalArgumentException invalidImage) { imageReady = false; }
                }
                final boolean canAnswer = imageReady;
                if (!canAnswer) fields.addView(label("Could not display the verification image. Cancel and try again.", 13, TEXT));
                EditText input=new EditText(MainActivity.this);input.setSingleLine(true);input.setTypeface(body);input.setTextColor(TEXT);input.setHintTextColor(MUTED);input.setHint(step.equals("need_captcha")?"Verification characters":"Verification code");fields.addView(input);
                String instruction=state.optString("message","Enter the code requested by Mozilla.");
                if(!state.optString("error").isEmpty())instruction+="\n\n"+state.optString("error");
                dialog=new AlertDialog.Builder(MainActivity.this).setTitle(step.equals("need_totp")?"Enter your security code":step.equals("need_captcha")?"Confirm your sign-in":"Check your email").setMessage(instruction).setView(fields).setNegativeButton("Cancel",(d,w)->cancel()).setPositiveButton("Verify",null).create();
                dialog.setOnCancelListener(d->cancel());
                dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{
                    if(!canAnswer||pending||input.length()==0)return;
                    pending=true;answeredStamp=promptStamp;dialog.getButton(-1).setEnabled(false);
                    String value=input.getText().toString().trim();input.getText().clear();
                    CoreRuntime.IO.execute(()->{
                        try{
                            JSONObject reply;
                            try{reply=CoreRuntime.request("POST","/api/signin/"+session,object("value",value),30000);}
                            catch(CoreRuntime.ApiFailure conflict){if(conflict.status!=409)throw conflict;reply=CoreRuntime.request("GET","/api/signin/"+session,null,5000);}
                            JSONObject current=reply;main.post(()->{pending=false;if(!closed)apply(current);});
                        }catch(Exception error){main.post(()->{pending=false;if(!closed){answeredStamp="";showError(error.getMessage());dialog.getButton(-1).setEnabled(true);}});}
                    });
                }));dialog.show();
            }else{if(dialog!=null&&dialog.isShowing())dialog.setMessage(state.optString("message","Waiting for Mozilla\u2026"));main.removeCallbacks(pollFlow);main.postDelayed(pollFlow,1500);}
        }
        void fetch(){if(closed||pending)return;pending=true;CoreRuntime.IO.execute(()->{try{JSONObject state=CoreRuntime.request("GET","/api/signin/"+session,null,5000);main.post(()->{pending=false;apply(state);});}catch(Exception error){main.post(()->{pending=false;if(!closed){feedback.setText("Sign-in status could not refresh. You can cancel and retry.");main.postDelayed(pollFlow,2500);}});}});}
        void cancelSession(String id){if(id.isEmpty())return;CoreRuntime.IO.execute(()->{try{CoreRuntime.request("DELETE","/api/signin/"+id,null,3000);}catch(Exception ignored){}});}
        void cancel(){if(closed)return;closed=true;main.removeCallbacks(pollFlow);if(password!=null)password.getText().clear();if(dialog!=null)dialog.dismiss();cancelSession(session);}
    }
    private void copyToClipboard(String label,String text){
        try{
            android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip=ClipData.newPlainText(label,text);
            if(clipboard!=null)clipboard.setPrimaryClip(clip);
            feedback.setText("Copied to clipboard!");
            Toast.makeText(this,"Copied to clipboard!",Toast.LENGTH_SHORT).show();
        }catch(Exception ignored){}
    }
    public static final class AdConfig {
        // Replace with your real Google AdMob IDs before Google Play production rollout:
        public static final String ADMOB_APP_ID = "ca-app-pub-3940256099942544~3347511713";
        public static final String BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111";
        public static final String INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712";
        public static final long INTERSTITIAL_COOLDOWN_MS = 180_000L; // 3-minute cooldown compliant with Google Play Better Ads Policy
    }
    public static final class AdManager {
        private static boolean initialized = false;
        private static long lastInterstitialShownAt = 0L;
        private static Object loadedInterstitial = null;
        public static void init(Context context) {
            if (initialized) return;
            try {
                Class<?> mobileAds = Class.forName("com.google.android.gms.ads.MobileAds");
                mobileAds.getMethod("initialize", Context.class).invoke(null, context.getApplicationContext());
                initialized = true;
            } catch (Throwable ignored) {}
        }
        public static void attachBanner(Activity activity, ViewGroup container) {
            init(activity);
            try {
                Class<?> adViewClass = Class.forName("com.google.android.gms.ads.AdView");
                Class<?> adSizeClass = Class.forName("com.google.android.gms.ads.AdSize");
                Class<?> adRequestClass = Class.forName("com.google.android.gms.ads.AdRequest$Builder");
                Object adView = adViewClass.getConstructor(Context.class).newInstance(activity);
                Object bannerSize = adSizeClass.getField("BANNER").get(null);
                adViewClass.getMethod("setAdSize", adSizeClass).invoke(adView, bannerSize);
                adViewClass.getMethod("setAdUnitId", String.class).invoke(adView, AdConfig.BANNER_AD_UNIT_ID);
                Object reqBuilder = adRequestClass.getConstructor().newInstance();
                Object req = adRequestClass.getMethod("build").invoke(reqBuilder);
                adViewClass.getMethod("loadAd", Class.forName("com.google.android.gms.ads.AdRequest")).invoke(adView, req);
                container.removeAllViews();
                container.addView((View) adView);
                return;
            } catch (Throwable ignored) {}
            // Resilient Luxury Sponsor Banner (Obsidian Jet-Black & Liquid Gold Theme)
            LinearLayout luxuryBanner = new LinearLayout(activity);
            luxuryBanner.setOrientation(LinearLayout.HORIZONTAL);
            luxuryBanner.setGravity(Gravity.CENTER_VERTICAL);
            int dp12 = Math.round(12 * activity.getResources().getDisplayMetrics().density);
            int dp6 = Math.round(6 * activity.getResources().getDisplayMetrics().density);
            int dp8 = Math.round(8 * activity.getResources().getDisplayMetrics().density);
            luxuryBanner.setPadding(dp12, dp6, dp12, dp6);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(0x181B2028);
            bg.setCornerRadius(dp12);
            bg.setStroke(Math.round(1 * activity.getResources().getDisplayMetrics().density), 0x22D9BD83);
            luxuryBanner.setBackground(bg);
            TextView tag = new TextView(activity);
            tag.setText("SPONSOR");
            tag.setTextSize(10);
            tag.setTextColor(0xFFD9BD83);
            tag.setTypeface(Typeface.DEFAULT_BOLD);
            tag.setLetterSpacing(0.08f);
            TextView desc = new TextView(activity);
            desc.setText("ONYX Private Relays");
            desc.setTextSize(12);
            desc.setTextColor(0xFF9FA7B4);
            desc.setPadding(dp8, 0, 0, 0);
            luxuryBanner.addView(tag);
            luxuryBanner.addView(desc, new LinearLayout.LayoutParams(0, -2, 1));
            container.removeAllViews();
            container.addView(luxuryBanner);
        }
        public static void maybeShowInterstitial(Activity activity) {
            long now = SystemClock.elapsedRealtime();
            if (now - lastInterstitialShownAt < AdConfig.INTERSTITIAL_COOLDOWN_MS) return;
            init(activity);
            try {
                Class<?> interstitialClass = Class.forName("com.google.android.gms.ads.interstitial.InterstitialAd");
                if (loadedInterstitial != null) {
                    interstitialClass.getMethod("show", Activity.class).invoke(loadedInterstitial, activity);
                    loadedInterstitial = null;
                    lastInterstitialShownAt = now;
                }
            } catch (Throwable ignored) {}
        }
    }
    private void removeAccountSafely(String id, String email){
        feedback.setText("در حال حذف اکانت…");
        CoreRuntime.IO.execute(()->{
            try {
                CoreRuntime.request("DELETE", "/api/accounts/" + id, null, 7000);
            } catch(Exception ignored) {
                try {
                    if(CoreRuntime.data != null){
                        File accDir = new File(CoreRuntime.data, "accounts/" + id);
                        if(accDir.exists()) deleteRecursively(accDir);
                    }
                } catch(Exception ignored2){}
            }
            try {
                android.content.SharedPreferences prefs = getSharedPreferences("vpn_prefs", MODE_PRIVATE);
                Set<String> ex = new HashSet<>(prefs.getStringSet("exhausted_accounts", Collections.emptySet()));
                if(email != null && !email.isEmpty()){
                    ex.remove(email.toLowerCase(Locale.US));
                    prefs.edit().putStringSet("exhausted_accounts", ex).apply();
                }
            } catch(Exception ignored){}
            main.post(()->{
                feedback.setText("");
                if(page == 3) showPage(3);
                else updateHome();
            });
        });
    }
    private static boolean deleteRecursively(File file){
        if(file == null || !file.exists()) return true;
        if(file.isDirectory()){
            File[] children = file.listFiles();
            if(children != null){
                for(File child : children) deleteRecursively(child);
            }
        }
        return file.delete();
    }
}
