package ir.building.mahmood;
import android.app.*;import android.os.*;import android.content.*;import android.database.*;import android.database.sqlite.*;import android.widget.*;import android.view.*;import android.graphics.Color;import android.text.InputType;import android.icu.util.Calendar;import android.icu.util.ULocale;import java.util.Locale;
public class MainActivity extends Activity {
 SQLiteDatabase db; LinearLayout root; String month; final int green=0xff75e2ba, navy=0xff081a31, gold=0xffeac36b, panelBlue=0xff173d69, buttonBlue=0xff173857;
 public void onCreate(Bundle b){setTheme(android.R.style.Theme_Material_NoActionBar);super.onCreate(b);db=openOrCreateDatabase("building.db",0,null);db.execSQL("CREATE TABLE IF NOT EXISTS tx(id INTEGER PRIMARY KEY, kind INTEGER, unit INTEGER, amount INTEGER, month TEXT, note TEXT)");ensureTxDate();db.execSQL("CREATE TABLE IF NOT EXISTS settings(k TEXT PRIMARY KEY,v INTEGER)");db.execSQL("INSERT OR IGNORE INTO settings VALUES('units',6),('fee',500000),('opening',0)");db.execSQL("CREATE TABLE IF NOT EXISTS residents(id INTEGER PRIMARY KEY, unit INTEGER NOT NULL, owner TEXT, ownerPhone TEXT, resident TEXT, phone TEXT, status TEXT, arrival TEXT, departure TEXT, contract TEXT, people TEXT, floor TEXT, parking TEXT, storage TEXT, notes TEXT, closed INTEGER DEFAULT 0)");db.execSQL("CREATE TABLE IF NOT EXISTS debts(id INTEGER PRIMARY KEY, unit INTEGER, name TEXT, reason TEXT, amount INTEGER, date TEXT, paid INTEGER DEFAULT 0)");db.execSQL("CREATE TABLE IF NOT EXISTS receipts(id INTEGER PRIMARY KEY, txid INTEGER, image TEXT)");ensureExpenseCategories();Calendar c=Calendar.getInstance(new ULocale("fa_IR@calendar=persian"));month=String.format(Locale.US,"%04d/%02d",c.get(1),c.get(2)+1);pendingShared=getIntent();page("ورود امن");}

 // The owner sets the password on this device once; no secret is embedded in the APK.
 static final String LOGIN_USER="mahmood";
 boolean authenticated=false, sessionShown=false, pickingExternal=false, resumed=false, autoAttempted=false, biometricRunning=false;
 Dialog authDialog; android.os.CancellationSignal biometricCancel; Intent pendingShared;
 SharedPreferences authPrefs(){return getSharedPreferences("private_auth_v1",MODE_PRIVATE);}
 boolean passwordReady(){return authPrefs().contains("salt")&&authPrefs().contains("verifier");}
 byte[] passwordHash(char[] secret,byte[] salt)throws Exception{
  javax.crypto.spec.PBEKeySpec spec=new javax.crypto.spec.PBEKeySpec(secret,salt,210000,256);
  try{return javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}finally{spec.clearPassword();java.util.Arrays.fill(secret,(char)0);}
 }
 boolean registerPassword(String password)throws Exception{
  byte[] salt=new byte[32];new java.security.SecureRandom().nextBytes(salt);
  byte[] hash=passwordHash(password.toCharArray(),salt);
  return authPrefs().edit().putString("salt",android.util.Base64.encodeToString(salt,2)).putString("verifier",android.util.Base64.encodeToString(hash,2)).commit();
 }
 boolean verifyPassword(String password)throws Exception{
  byte[] salt=android.util.Base64.decode(authPrefs().getString("salt",""),2),stored=android.util.Base64.decode(authPrefs().getString("verifier",""),2);
  return java.security.MessageDigest.isEqual(stored,passwordHash(password.toCharArray(),salt));
 }
 boolean biometricAvailable(){
  try{
   android.app.KeyguardManager km=(android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE);if(km==null||!km.isDeviceSecure())return false;
   if(Build.VERSION.SDK_INT>=30){android.hardware.biometrics.BiometricManager bm=getSystemService(android.hardware.biometrics.BiometricManager.class);return bm!=null&&bm.canAuthenticate(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG)==android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS;}
   android.hardware.fingerprint.FingerprintManager fm=getSystemService(android.hardware.fingerprint.FingerprintManager.class);return fm!=null&&fm.isHardwareDetected()&&fm.hasEnrolledFingerprints();
  }catch(Exception e){return false;}
 }
 EditText authInput(LinearLayout form,String hint,String value,boolean secret){EditText e=field(form,hint,value,false);e.setSingleLine(true);e.setTextDirection(View.TEXT_DIRECTION_LTR);e.setGravity(Gravity.CENTER);if(secret)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);else e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);return e;}
 void showAuthentication(){
  if(authenticated||isFinishing()||(authDialog!=null&&authDialog.isShowing()))return;
  autoAttempted=false;boolean setup=!passwordReady();
  Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);authDialog=dialog;dialog.setCancelable(false);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(navy);
  LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);form.setGravity(Gravity.CENTER);form.setPadding(dp(24),dp(34),dp(24),dp(28));form.setBackgroundColor(navy);scroll.addView(form);
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.building_icon);form.addView(logo,new LinearLayout.LayoutParams(-1,dp(100)));
  TextView heading=caption(form,"مدیریت هوشمند ساختمان",23,gold,true);heading.setGravity(Gravity.CENTER);
  LinearLayout box=panel(form);TextView title=caption(box,setup?"تنظیم رمز ورود (فقط بار اول)":"ورود امن به برنامه",20,gold,true);title.setGravity(Gravity.CENTER);
  caption(box,"نام کاربری",14,muted,true);EditText user=authInput(box,"نام کاربری",LOGIN_USER,false);user.setEnabled(false);user.setTextColor(ink);
  caption(box,setup?"رمز موردنظر را وارد کنید":"رمز عبور",14,muted,true);EditText pass=authInput(box,"رمز عبور","",true);
  EditText confirm=setup?authInput(box,"تکرار رمز عبور","",true):null;
  if(setup)caption(box,"رمز فقط در همین گوشی به شکل هش ذخیره می‌شود. از اجراهای بعد، اثر انگشت به‌صورت خودکار درخواست می‌شود.",13,muted,false);
  action(box,setup?"ثبت رمز و ورود":"ورود با رمز عبور",gold,()->{
   String pw=pass.getText().toString();
   if(setup){if(pw.length()<8||pw.length()>128||!pw.equals(confirm.getText().toString())){pass.setError("رمز حداقل ۸ کاراکتر باشد و تکرار آن یکسان باشد");return;}
    try{if(!registerPassword(pw))throw new IllegalStateException();pass.setText("");confirm.setText("");unlock();}catch(Exception e){pass.setError("رمز ذخیره نشد؛ دوباره تلاش کنید");}return;
   }
   long now=System.currentTimeMillis(),blocked=authPrefs().getLong("blocked_until",0);if(blocked>now){toast("لطفاً "+((blocked-now+999)/1000)+" ثانیه صبر کنید");return;}
   try{if(pw.length()<=128&&verifyPassword(pw)){authPrefs().edit().remove("failures").remove("blocked_until").apply();pass.setText("");unlock();}else{int fails=authPrefs().getInt("failures",0)+1;SharedPreferences.Editor ed=authPrefs().edit();if(fails>=5){ed.putInt("failures",0).putLong("blocked_until",now+30000);toast("پنج تلاش ناموفق؛ ۳۰ ثانیه صبر کنید");}else{ed.putInt("failures",fails);pass.setError("رمز عبور اشتباه است");}ed.apply();}}catch(Exception e){pass.setError("خطا در بررسی رمز");}
  });
  if(!setup){if(biometricAvailable()){action(box,"ورود با اثر انگشت",green,()->startBiometric());}else caption(box,"اثر انگشت فعال روی گوشی یافت نشد؛ با رمز عبور وارد شوید.",13,muted,false);}
  action(form,"خروج",red,()->finishAndRemoveTask());
  dialog.setContentView(scroll);if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
  dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);
  if(!setup&&biometricAvailable())scheduleBiometric();
 }
 void scheduleBiometric(){if(autoAttempted||authenticated||!resumed||!passwordReady()||!biometricAvailable())return;autoAttempted=true;new Handler(Looper.getMainLooper()).postDelayed(()->{if(resumed&&!authenticated&&!isFinishing()&&authDialog!=null&&authDialog.isShowing())startBiometric();},350);}
 void startBiometric(){
  if(authenticated||biometricRunning||!resumed||!passwordReady()||!biometricAvailable()){if(!biometricAvailable())toast("اثر انگشت روی گوشی فعال نیست");return;}
  biometricRunning=true;android.os.CancellationSignal signal=new android.os.CancellationSignal();biometricCancel=signal;
  try{
   if(Build.VERSION.SDK_INT>=28){
    android.hardware.biometrics.BiometricPrompt.Builder builder=new android.hardware.biometrics.BiometricPrompt.Builder(this).setTitle("ورود به مدیریت ساختمان").setSubtitle("اثر انگشت ثبت‌شده گوشی را تأیید کنید").setNegativeButton("ورود با رمز",getMainExecutor(),(d,w)->{biometricRunning=false;});
    if(Build.VERSION.SDK_INT>=30)builder.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG);
    builder.build().authenticate(signal,getMainExecutor(),new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
     @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult result){if(biometricCancel==signal&&!authenticated){biometricRunning=false;unlock();}}
     @Override public void onAuthenticationError(int code,CharSequence message){if(biometricCancel==signal){biometricRunning=false;biometricCancel=null;}}
    });
   }else{
    android.hardware.fingerprint.FingerprintManager fm=getSystemService(android.hardware.fingerprint.FingerprintManager.class);
    AlertDialog fp=new AlertDialog.Builder(this).setTitle("ورود با اثر انگشت").setMessage("انگشت خود را روی حسگر قرار دهید.").setNegativeButton("ورود با رمز",(d,w)->signal.cancel()).create();
    fp.setOnCancelListener(d->signal.cancel());fp.show();
    fm.authenticate(null,signal,0,new android.hardware.fingerprint.FingerprintManager.AuthenticationCallback(){
     @Override public void onAuthenticationSucceeded(android.hardware.fingerprint.FingerprintManager.AuthenticationResult result){if(biometricCancel==signal&&!authenticated){biometricRunning=false;fp.dismiss();unlock();}}
     @Override public void onAuthenticationError(int code,CharSequence message){if(biometricCancel==signal){biometricRunning=false;biometricCancel=null;fp.dismiss();}}
     @Override public void onAuthenticationFailed(){if(fp.isShowing())fp.setMessage("اثر انگشت شناسایی نشد؛ دوباره تلاش کنید.");}
    },new Handler(Looper.getMainLooper()));
   }
  }catch(Exception e){biometricRunning=false;biometricCancel=null;toast("ورود با رمز عبور در دسترس است");}
 }
 void unlock(){
  if(authenticated||isFinishing())return;
  authenticated=true;biometricRunning=false;android.os.CancellationSignal signal=biometricCancel;biometricCancel=null;if(signal!=null&&!signal.isCanceled())signal.cancel();
  if(authDialog!=null){authDialog.dismiss();authDialog=null;}
  if(!sessionShown){sessionShown=true;home();}
  Intent share=pendingShared;pendingShared=null;if(share!=null)importShared(share);
 }
 @Override protected void onResume(){super.onResume();resumed=true;if(!authenticated){showAuthentication();scheduleBiometric();}}
 @Override protected void onPause(){resumed=false;super.onPause();}
 @Override protected void onStop(){super.onStop();if(authenticated&&!pickingExternal&&!isFinishing()&&!isChangingConfigurations()){authenticated=false;autoAttempted=false;}if(!authenticated)autoAttempted=false;if(!authenticated&&biometricRunning){android.os.CancellationSignal signal=biometricCancel;biometricCancel=null;biometricRunning=false;if(signal!=null)signal.cancel();autoAttempted=false;}}
 @Override protected void onDestroy(){if(biometricCancel!=null)biometricCancel.cancel();if(authDialog!=null)authDialog.dismiss();super.onDestroy();}
 void ensureTxDate(){boolean found=false;try(Cursor c=db.rawQuery("PRAGMA table_info(tx)",null)){while(c.moveToNext())if("txdate".equals(c.getString(c.getColumnIndexOrThrow("name"))))found=true;}if(!found)db.execSQL("ALTER TABLE tx ADD COLUMN txdate TEXT");}
 long val(String sql,String...args){try(Cursor c=db.rawQuery(sql,args)){return c.moveToFirst()?c.getLong(0):0;}}
 long setting(String k){return val("SELECT v FROM settings WHERE k=?",k);}
 String grouped(long n){return String.format(Locale.US,"%,d",n).replace(',','/');}
 String money(long n){return "\u2066"+grouped(n)+"\u2069 تومان";}
 void page(String title){
  getWindow().setStatusBarColor(navy);getWindow().setNavigationBarColor(navy);getWindow().getDecorView().setSystemUiVisibility(0);
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setBackgroundColor(navy);
  root=new LinearLayout(this);root.setOrientation(1);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setPadding(dp(16),dp(12),dp(16),dp(22));root.setBackgroundColor(navy);sc.addView(root);setContentView(sc);
  if(android.os.Build.VERSION.SDK_INT>=35){sc.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});sc.requestApplyInsets();}
  TextView heading=new TextView(this);heading.setText(title);heading.setTextSize(23);heading.setTypeface(null,android.graphics.Typeface.BOLD);heading.setTextColor(ink);heading.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);heading.setPadding(dp(14),dp(16),dp(14),dp(16));heading.setBackground(surface(0xff102c4a,16,gold));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);root.addView(heading,lp);
 }
 void label(String t,int size){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(size>=20?gold:ink);if(size>=20)v.setTypeface(null,android.graphics.Typeface.BOLD);v.setPadding(dp(8),dp(8),dp(8),dp(8));root.addView(v);}
 void button(String t,Runnable r){action(root,t,gold,r);}
 EditText field(LinearLayout l,String hint,String value,boolean numeric){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setTextColor(ink);e.setHintTextColor(muted);e.setBackground(surface(0xff102c4a,12,gold));e.setPadding(dp(13),dp(12),dp(13),dp(12));e.setMinHeight(dp(48));if(numeric)e.setInputType(InputType.TYPE_CLASS_NUMBER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);l.addView(e,lp);return e;}
 EditText dateField(LinearLayout parent,String hint,String value){EditText e=field(parent,hint,value,false);e.setSingleLine(true);e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);e.setTextDirection(View.TEXT_DIRECTION_LTR);e.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);return e;}
 void styleSpinner(Spinner sp,String[] options){ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,options){@Override public View getView(int p,View old,android.view.ViewGroup g){TextView t=(TextView)super.getView(p,old,g);t.setTextColor(ink);t.setText(options[p]+"  ▾");t.setPadding(dp(10),dp(12),dp(10),dp(12));return t;}@Override public View getDropDownView(int p,View old,android.view.ViewGroup g){TextView t=(TextView)super.getDropDownView(p,old,g);t.setTextColor(0xff081a31);t.setBackgroundColor(0xfff1f5fa);return t;}};a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sp.setAdapter(a);sp.setBackground(surface(buttonBlue,12,gold));sp.setPadding(dp(8),0,dp(8),0);sp.setMinimumHeight(dp(48));}
 String numericDigits(CharSequence text){StringBuilder b=new StringBuilder();for(int i=0;i<text.length();i++){char c=text.charAt(i);int d=Character.digit(c,10);if(d>=0)b.append((char)('0'+d));else if(c!='/'&&c!=','&&c!='٬'&&c!='،'&&!Character.isWhitespace(c))throw new IllegalArgumentException();}return b.toString();}
 String groupDigits(String digits){StringBuilder b=new StringBuilder();for(int i=0;i<digits.length();i++){if(i>0&&(digits.length()-i)%3==0)b.append('/');b.append(digits.charAt(i));}return b.toString();}
 long number(EditText e){return Long.parseLong(numericDigits(e.getText()));}
 void formatAmount(EditText e,String initial){
  e.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩/,٬،"));e.setRawInputType(InputType.TYPE_CLASS_NUMBER);e.setSingleLine(true);e.setTextDirection(View.TEXT_DIRECTION_LTR);e.setGravity(Gravity.CENTER);e.setText(groupDigits(numericDigits(initial)));e.setSelectAllOnFocus(true);
  e.addTextChangedListener(new android.text.TextWatcher(){boolean changing=false;public void beforeTextChanged(CharSequence t,int start,int count,int after){}public void onTextChanged(CharSequence t,int start,int before,int count){}public void afterTextChanged(android.text.Editable t){if(changing)return;try{String raw=t.toString(),next=groupDigits(numericDigits(raw));if(next.equals(raw))return;int pos=Math.max(0,Math.min(e.getSelectionStart(),raw.length()));int digitsBefore=numericDigits(raw.substring(0,pos)).length();changing=true;t.replace(0,t.length(),next);int newPos=0,seen=0;while(newPos<next.length()&&seen<digitsBefore){if(Character.isDigit(next.charAt(newPos)))seen++;newPos++;}e.setSelection(newPos);}catch(Exception ignored){}finally{changing=false;}}});
 }
 EditText amountField(LinearLayout parent,String title,String initial){
  caption(parent,title,15,gold,true);LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setOrientation(0);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));EditText e=field(row,"مبلغ را وارد کنید","",true);e.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));formatAmount(e,initial);TextView currency=caption(row,"تومان",15,gold,true);currency.setPadding(dp(10),0,dp(8),0);return e;
 }
 EditText settingInput(String title,String initial,boolean monetary){
  LinearLayout box=panel(root);LinearLayout row=new LinearLayout(this);row.setOrientation(0);row.setGravity(Gravity.CENTER_VERTICAL);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);box.addView(row,new LinearLayout.LayoutParams(-1,-2));
  TextView name=new TextView(this);name.setText(title);name.setTextColor(gold);name.setTextSize(15);name.setTypeface(null,android.graphics.Typeface.BOLD);name.setPadding(0,0,dp(8),0);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout values=new LinearLayout(this);values.setOrientation(1);row.addView(values,new LinearLayout.LayoutParams(0,-2,1.15f));
  EditText e=field(values,monetary?"مبلغ را وارد کنید":"تعداد","",true);if(monetary){formatAmount(e,initial);TextView unit=caption(values,"تومان",13,muted,false);unit.setGravity(Gravity.CENTER);}else{e.setText(initial);e.setSingleLine(true);e.setGravity(Gravity.CENTER);e.setSelectAllOnFocus(true);}
  return e;
 }
 final int ink=0xfff3f8ff, muted=0xffc7e2ee, blue=0xff83d8ff, red=0xffff9a91;
 int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
 android.graphics.drawable.GradientDrawable surface(int color,int radius,int border){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(dp(1.3f),border);return d;}
 android.graphics.drawable.GradientDrawable bg(int color,int radius){return surface(color,radius,0);}
 LinearLayout panel(LinearLayout parent){LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(14),dp(11),dp(14),dp(11));box.setBackground(surface(panelBlue,15,gold));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(5),0,dp(5));parent.addView(box,lp);return box;}
 TextView caption(LinearLayout parent,String text,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(4),0,dp(4));if(bold)v.setTypeface(null,android.graphics.Typeface.BOLD);parent.addView(v);return v;}
 void section(String text){TextView t=caption(root,text,20,gold,true);t.setPadding(dp(4),dp(14),dp(4),dp(7));}
 void metric(LinearLayout parent,String name,long amount,int color){LinearLayout box=panel(parent);caption(box,name,14,muted,false);caption(box,money(amount),23,color,true);}
 void action(LinearLayout parent,String title,int color,Runnable r){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(16);b.setTextColor(ink);b.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);b.setPadding(dp(16),dp(12),dp(16),dp(12));b.setMinHeight(dp(50));b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33eac36b),surface(buttonBlue,13,color),null));b.setBackgroundTintList(null);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);parent.addView(b,lp);b.setOnClickListener(v->r.run());}
 long amount(String where,String[] args){return val("SELECT COALESCE(SUM(amount),0) FROM tx WHERE "+where,args);}
 String incomeType="kind=1";
 class SquareTile extends LinearLayout{
  SquareTile(){super(MainActivity.this);setOrientation(1);setGravity(Gravity.CENTER);setPadding(dp(6),dp(5),dp(6),dp(5));setBackground(surface(panelBlue,14,gold));}
  @Override protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w);if(MeasureSpec.getMode(w)==MeasureSpec.EXACTLY&&width>0)super.onMeasure(w,MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY));else super.onMeasure(w,h);}
 }
 LinearLayout tileRow(LinearLayout parent){LinearLayout row=new LinearLayout(this);row.setOrientation(0);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);row.setGravity(Gravity.TOP);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);parent.addView(row,p);return row;}
 SquareTile square(LinearLayout row){SquareTile box=new SquareTile();LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);row.addView(box,p);return box;}
 void squareMetric(LinearLayout row,String title,long value,int color){
  SquareTile box=square(row);TextView name=new TextView(this);name.setText(title);name.setTextColor(muted);name.setTextSize(12);name.setGravity(Gravity.CENTER);name.setMaxLines(3);box.addView(name,new LinearLayout.LayoutParams(-1,0,1.2f));
  TextView n=new TextView(this);n.setText(grouped(value));n.setTextColor(color);n.setTypeface(null,android.graphics.Typeface.BOLD);n.setTextDirection(View.TEXT_DIRECTION_LTR);n.setGravity(Gravity.CENTER);n.setSingleLine(true);n.setAutoSizeTextTypeUniformWithConfiguration(9,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);box.addView(n,new LinearLayout.LayoutParams(-1,0,1));
  TextView unit=new TextView(this);unit.setText("تومان");unit.setTextColor(gold);unit.setTextSize(11);unit.setGravity(Gravity.CENTER);box.addView(unit,new LinearLayout.LayoutParams(-1,0,.7f));box.setContentDescription(title+" "+money(value));
 }
 void tileAction(LinearLayout row,String title,Runnable run){
  SquareTile box=square(row);box.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33eac36b),surface(buttonBlue,14,gold),null));TextView t=new TextView(this);t.setText(title);t.setTextSize(15);t.setTextColor(ink);t.setGravity(Gravity.CENTER);t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(dp(4),dp(4),dp(4),dp(4));t.setAutoSizeTextTypeUniformWithConfiguration(12,17,1,android.util.TypedValue.COMPLEX_UNIT_SP);box.addView(t,new LinearLayout.LayoutParams(-1,-1));box.setClickable(true);box.setFocusable(true);box.setOnClickListener(v->run.run());box.setContentDescription(title);
 }
 void home(){
  page("مدیریت هوشمند ساختمان");
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.building_icon);root.addView(logo,new LinearLayout.LayoutParams(-1,dp(78)));
  caption(root,"ماه گزارش: "+month,16,muted,true);
  long income=amount(incomeType+" AND month=?",new String[]{month}),expense=amount("kind=0 AND month=?",new String[]{month});
  LinearLayout summary=tileRow(root);
  squareMetric(summary,"موجودی صندوق",setting("opening")+val("SELECT COALESCE(SUM(CASE WHEN kind=1 THEN amount ELSE -amount END),0) FROM tx"),gold);
  squareMetric(summary,"کل هزینه‌ها\nهمه ماه‌ها",amount("kind=0",new String[0]),red);
  squareMetric(summary,"مطالبات\nوصول‌نشده",val("SELECT COALESCE(SUM(amount-paid),0) FROM debts"),red);
  section("ثبت و مدیریت عملیات");
  LinearLayout operations=tileRow(root);tileAction(operations,"ثبت شارژ\nواحد",()->entry(1));tileAction(operations,"ثبت هزینه\nجدید",()->entry(0));tileAction(operations,"مدیریت و ویرایش\nهزینه‌ها",()->managementMenu());
  LinearLayout finance=tileRow(root);tileAction(finance,"مدیریت\nبدهکاران",()->debts());tileAction(finance,"موجودی\nقبلی حساب",()->openingBalance());tileAction(finance,"وضعیت شارژ\nواحدها",()->units());
  section("واحدها و ساکنان");
  button("مدیریت واحدها و ساکنان",()->residentList());
  section("تنظیمات و پشتیبانی");
  button("تغییر ماه گزارش",()->{EditText e=new EditText(this);e.setText(month);e.setHint("1405/09 یا 1405/09/17");e.setSingleLine(true);new AlertDialog.Builder(this).setTitle("ماه گزارش (شمسی)").setView(e).setPositiveButton("تأیید",(d,w)->{String m=digits(e.getText().toString());if(validMonth(m)||fullDate(m)){month=m.substring(0,7);home();}else toast("نمونه صحیح: 1405/09 یا 1405/09/17");}).setNegativeButton("لغو",null).show();});
  button("پشتیبان‌گیری و بازیابی",()->{try{backupPage();}catch(Exception e){toast("خطای صفحه پشتیبان: "+e.getClass().getSimpleName());}});
  button("تنظیمات",()->settings());
  section("گزارش‌ها و اینفوگرافیک");
  infographic(root,income,expense);
  button("گزارش تصویری و تحلیل مالی",()->reports());
  button("ریز تراکنش‌ها و فیلتر تاریخ",()->openHistory(0));
  button("اشتراک گزارش ماهانه",()->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,"گزارش "+month+"\nدریافتی شارژ و وصول بدهی: "+money(income)+"\nهزینه: "+money(expense)+"\nخالص ماه: "+money(income-expense));startActivity(Intent.createChooser(i,"ارسال گزارش"));});
  button("خروج از برنامه",()->new AlertDialog.Builder(this).setTitle("خروج").setMessage("از برنامه خارج می‌شوید؟").setPositiveButton("خروج",(d,w)->finishAndRemoveTask()).setNegativeButton("لغو",null).show());
 }
 boolean validMonth(String m){return m.matches("[0-9]{4}/(0[1-9]|1[0-2])");}
 void bar(LinearLayout parent,String title,long value,long max,int color){
  caption(parent,title+" • "+money(value),14,ink,false);
  LinearLayout track=new LinearLayout(this);track.setOrientation(0);track.setBackground(bg(0xff081a31,5));
  parent.addView(track,new LinearLayout.LayoutParams(-1,dp(12)));
  if(value>0&&max>0){float ratio=(float)Math.min(1d,(double)value/max);View fill=new View(this);fill.setBackground(bg(color,5));track.addView(fill,new LinearLayout.LayoutParams(0,-1,ratio));if(ratio<1)track.addView(new View(this),new LinearLayout.LayoutParams(0,-1,1-ratio));}
 }
 class FinancialRing extends View {
  final long incoming,outgoing;final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  FinancialRing(long i,long o){super(MainActivity.this);incoming=i;outgoing=o;setContentDescription("نسبت دریافتی "+money(i)+" به هزینه "+money(o));}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float size=Math.min(getWidth(),getHeight()),r=size*.35f,cx=getWidth()/2f,cy=getHeight()/2f;paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(dp(13));paint.setColor(0xff0a213c);c.drawCircle(cx,cy,r,paint);double sum=(double)incoming+outgoing;if(sum>0){android.graphics.RectF bounds=new android.graphics.RectF(cx-r,cy-r,cx+r,cy+r);float part=(float)(360d*incoming/sum);paint.setColor(green);if(part>0)c.drawArc(bounds,-90,part,false,paint);paint.setColor(red);if(part<360)c.drawArc(bounds,-90+part,360-part,false,paint);}paint.setStyle(android.graphics.Paint.Style.FILL);paint.setTextAlign(android.graphics.Paint.Align.CENTER);paint.setColor(gold);paint.setTextSize(dp(14));c.drawText(sum>0?"جریان مالی":"بدون تراکنش",cx,cy+dp(5),paint);}
 }
 void infographic(LinearLayout parent,long income,long expenses){
  LinearLayout card=panel(parent);TextView title=caption(card,"جریان مالی",19,gold,true);title.setGravity(Gravity.CENTER);
  card.addView(new FinancialRing(income,expenses),new LinearLayout.LayoutParams(-1,dp(146)));
  long max=Math.max(1,Math.max(income,expenses));bar(card,"دریافتی‌ها",income,max,green);bar(card,"هزینه‌ها",expenses,max,red);
  long net=income-expenses;caption(card,"خالص دوره: "+money(net),18,net<0?red:gold,true);
 }
 void reports(){
  page("گزارش تصویری مالی");
  caption(root,"ماه انتخابی: "+month,16,muted,true);
  String[] ar={month};infographic(root,amount(incomeType+" AND month=?",ar),amount("kind=0 AND month=?",ar));
  section("تفکیک هزینه‌های ماه");
  java.util.LinkedHashMap<String,Long> groups=new java.util.LinkedHashMap<>();long total=0;
  try(Cursor c=db.rawQuery("SELECT note,amount FROM tx WHERE kind=0 AND month=?",ar)){while(c.moveToNext()){String note=c.getString(0);String cat=note==null?"متفرقه":note.split(" - ",2)[0].trim();if(cat.isEmpty())cat="متفرقه";long v=c.getLong(1);groups.put(cat,groups.containsKey(cat)?groups.get(cat)+v:v);total+=v;}}
  LinearLayout card=panel(root);if(groups.isEmpty())caption(card,"هزینه‌ای برای این ماه ثبت نشده است.",15,muted,false);
  java.util.ArrayList<java.util.Map.Entry<String,Long>> list=new java.util.ArrayList<>(groups.entrySet());list.sort((a,b)->Long.compare(b.getValue(),a.getValue()));for(java.util.Map.Entry<String,Long> g:list)bar(card,g.getKey()+" ("+String.format(Locale.US,"%.0f",100d*g.getValue()/Math.max(1,total))+"٪)",g.getValue(),total,red);
  section("روند دریافت و هزینه • همه ماه‌ها");
  java.util.ArrayList<String> months=new java.util.ArrayList<>();java.util.ArrayList<long[]> rows=new java.util.ArrayList<>();long max=1;
  try(Cursor c=db.rawQuery("SELECT month,SUM(CASE WHEN kind=1 THEN amount ELSE 0 END),SUM(CASE WHEN kind=0 THEN amount ELSE 0 END) FROM tx GROUP BY month ORDER BY month DESC",null)){while(c.moveToNext()){months.add(c.getString(0));long[] row={c.getLong(1),c.getLong(2)};rows.add(row);max=Math.max(max,Math.max(row[0],row[1]));}}
  if(rows.isEmpty())caption(root,"هنوز تراکنشی ثبت نشده است.",15,muted,false);
  for(int j=0;j<rows.size();j++){LinearLayout box=panel(root);caption(box,months.get(j),17,ink,true);long[] row=rows.get(j);bar(box,"دریافتی",row[0],max,green);bar(box,"هزینه",row[1],max,red);}
  button("ریز تراکنش‌ها",()->openHistory(0));button("بازگشت",()->home());
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 final String[] expenseTypes={"سرویس آسانسور","قبض آب","قبض برق","قبض گاز","نظافت","مواد شوینده","تعمیر جک پارکینگ","آیفون","دوربین مداربسته","تعمیر آسانسور","متفرقه"};
 boolean validCategoryText(String name){return name!=null&&!name.trim().isEmpty()&&name.equals(name.trim())&&name.length()<=80&&!name.contains(" - ")&&!name.contains("\n")&&!name.contains("\r");}
 void ensureExpenseCategories(){
  db.execSQL("CREATE TABLE IF NOT EXISTS expense_categories(name TEXT NOT NULL PRIMARY KEY)");
  if(val("SELECT COUNT(*) FROM expense_categories")==0)for(String name:expenseTypes)db.execSQL("INSERT OR IGNORE INTO expense_categories(name) VALUES(?)",new Object[]{name});
  try(Cursor c=db.rawQuery("SELECT DISTINCT note FROM tx WHERE kind=0 AND note IS NOT NULL",null)){while(c.moveToNext()){String note=c.getString(0);int idx=note.indexOf(" - ");if(idx>0){String name=note.substring(0,idx).trim();if(validCategoryText(name))db.execSQL("INSERT OR IGNORE INTO expense_categories(name) VALUES(?)",new Object[]{name});}}}
 }
 java.util.ArrayList<String> expenseCategories(){java.util.ArrayList<String> categories=new java.util.ArrayList<>();try(Cursor c=db.rawQuery("SELECT name FROM expense_categories ORDER BY rowid",null)){while(c.moveToNext())categories.add(c.getString(0));}return categories;}
 String categoryKey(String s){return s.trim().replace('ي','ی').replace('ك','ک').replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
 boolean categoryDuplicate(String candidate,String old){for(String name:expenseCategories())if(!name.equals(old)&&categoryKey(name).equals(categoryKey(candidate)))return true;return false;}
 void categoryDialog(Spinner spinner,boolean rename){
  final String old=rename&&spinner.getSelectedItem()!=null?spinner.getSelectedItem().toString():null;
  if(rename&&old==null){toast("ابتدا یک دسته هزینه انتخاب کنید");return;}
  LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(18),dp(10),dp(18),dp(10));EditText name=field(form,"نام دسته هزینه",old==null?"":old,false);name.setSingleLine(true);name.setSelectAllOnFocus(true);
  if(rename)caption(form,"نام جدید در فهرست و هزینه‌های ثبت‌شده همین دسته اعمال می‌شود.",14,muted,false);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle(rename?"ویرایش نام دسته هزینه":"افزودن دسته هزینه").setView(form).setNegativeButton("لغو",null).setPositiveButton("ذخیره",null).create();dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String next=name.getText().toString().trim();if(!validCategoryText(next)){name.setError("نام معتبر وارد کنید (حداکثر ۸۰ حرف و بدون جداکننده - )");return;}if(categoryDuplicate(next,old)){name.setError("این دسته قبلاً ثبت شده است");return;}
   try{db.beginTransaction();try{if(old==null){db.execSQL("INSERT INTO expense_categories(name) VALUES(?)",new Object[]{next});}else if(!old.equals(next)){ContentValues update=new ContentValues();update.put("name",next);if(db.update("expense_categories",update,"name=?",new String[]{old})==0)db.execSQL("INSERT INTO expense_categories(name) VALUES(?)",new Object[]{next});String prefix=old+" - ";db.execSQL("UPDATE tx SET note=? || substr(note,length(?)+1) WHERE kind=0 AND (note=? OR substr(note,1,length(?))=?)",new Object[]{next,old,old,prefix,prefix});}db.setTransactionSuccessful();}finally{db.endTransaction();}
    java.util.ArrayList<String> categories=expenseCategories();styleSpinner(spinner,categories.toArray(new String[0]));int selected=categories.indexOf(next);if(selected>=0)spinner.setSelection(selected);dialog.dismiss();toast(old==null?"دسته جدید اضافه شد":"نام دسته ویرایش شد");
   }catch(Exception ex){name.setError("ذخیره انجام نشد؛ دوباره تلاش کنید");}
  }));dialog.show();
 }
 void entry(int kind){entryForm(kind,0);}
 void editExpense(long id){entryForm(0,id);}
 void editCharge(long id){entryForm(1,id);}
 void entryForm(int kind,long id){
  pendingImage=null;receiptStatus=null;boolean editing=id!=0;String oldAmount=kind==1?""+setting("fee"):"",oldDate=month.equals(today().substring(0,7))?today():month+"/",oldNote="";int oldCategory=0;boolean existingReceipt=false;
  java.util.ArrayList<String> categories=expenseCategories();
  if(editing){try(Cursor c=db.rawQuery("SELECT amount,month,note,txdate,unit FROM tx WHERE id=? AND kind=? AND (kind=0 OR unit>0)",new String[]{""+id,""+kind})){if(!c.moveToFirst()){toast("تراکنش یافت نشد");history();return;}oldAmount=""+c.getLong(0);oldDate=c.isNull(3)||c.getString(3).isEmpty()?c.getString(1)+"/":c.getString(3);String note=c.getString(2);if(kind==1){oldCategory=Math.max(0,c.getInt(4)-1);oldNote=note==null?"":note;}else if(note!=null){String[] parts=note.split(" - ",2);if(parts.length==2){oldCategory=categories.indexOf(parts[0]);if(oldCategory<0){categories.add(parts[0]);oldCategory=categories.size()-1;}oldNote=parts[1];}else{oldCategory=categories.indexOf(note);if(oldCategory<0){oldCategory=Math.max(0,categories.indexOf("متفرقه"));oldNote=note;}}}}existingReceipt=val("SELECT COUNT(*) FROM receipts WHERE txid=?",""+id)>0;}
  page(editing?(kind==1?"ویرایش شارژ":"ویرایش هزینه"):kind==1?"ثبت شارژ":"ثبت هزینه");Spinner sp=new Spinner(this);String[] options;if(kind==1){options=new String[(int)Math.max(setting("units"),oldCategory+1)];for(int i=0;i<options.length;i++)options[i]="واحد "+(i+1);}else options=categories.toArray(new String[0]);styleSpinner(sp,options);caption(root,kind==1?"واحد":"دسته هزینه",14,muted,true);root.addView(sp);sp.setSelection(oldCategory);
  if(kind==0){button("＋ افزودن دسته هزینه جدید",()->categoryDialog(sp,false));button("ویرایش نام دسته انتخاب‌شده",()->categoryDialog(sp,true));}
  EditText a=amountField(root,kind==1?"مبلغ شارژ واحد":"مبلغ هزینه",oldAmount);
  final String originalDate=oldDate;final boolean legacyDate=editing&&!fullDate(oldDate);caption(root,"تاریخ کامل شمسی (سال/ماه/روز)",14,gold,true);EditText m=dateField(root,"مثال 1405/09/17",oldDate);if(legacyDate)caption(root,"در نسخه قبلی روز ثبت نشده بود؛ اگر روز صحیح را نمی‌دانید، ماه قبلی را بدون تغییر نگه دارید.",13,muted,false);
  caption(root,"شرح / شماره رسید",14,muted,true);EditText n=field(root,"شرح / شماره رسید",oldNote,false);
  if(kind==0){receiptStatus=new TextView(this);receiptStatus.setTextColor(ink);receiptStatus.setText(existingReceipt?"تصویر قبلی محفوظ است":"بدون تصویر رسید");root.addView(receiptStatus);if(existingReceipt)button("مشاهده تصویر فعلی",()->showReceipt(id));button(existingReceipt?"تعویض تصویر رسید":"افزودن تصویر رسید",()->pickReceipt());}
  button(editing?"ذخیره تغییرات":"ذخیره",()->{try{long value=number(a);String date=digits(m.getText().toString());boolean keepLegacy=legacyDate&&date.equals(originalDate);if(value<=0||value>1000000000000L||(!fullDate(date)&&!keepLegacy))throw new IllegalArgumentException();String mo=date.substring(0,7);db.beginTransaction();try{ContentValues v=new ContentValues();v.put("kind",kind);v.put("unit",kind==1?sp.getSelectedItemPosition()+1:0);v.put("amount",value);v.put("month",mo);if(keepLegacy)v.putNull("txdate");else v.put("txdate",date);v.put("note",(kind==0?sp.getSelectedItem()+" - ":"")+n.getText());long savedId;if(editing){if(db.update("tx",v,"id=? AND kind=? AND (kind=0 OR unit>0)",new String[]{""+id,""+kind})!=1)throw new IllegalStateException();savedId=id;}else savedId=db.insertOrThrow("tx",null,v);if(kind==0&&pendingImage!=null){if(editing)db.delete("receipts","txid=?",new String[]{""+savedId});db.execSQL("INSERT INTO receipts(txid,image) VALUES(?,?)",new Object[]{savedId,pendingImage});}db.setTransactionSuccessful();}finally{db.endTransaction();}pendingImage=null;receiptStatus=null;if(editing){toast(kind==1?"شارژ ویرایش شد":"هزینه ویرایش شد");history();}else home();}catch(Exception ex){toast("ذخیره انجام نشد؛ مبلغ و تاریخ کامل شمسی را بررسی کنید");}});
  button("بازگشت",()->{pendingImage=null;receiptStatus=null;if(editing)history();else home();});
 }
 void units(){page("وضعیت شارژ "+month);for(int i=1;i<=setting("units");i++){long paid=val("SELECT COALESCE(SUM(amount),0) FROM tx WHERE kind=1 AND month=? AND unit=?",month,""+i);long diff=setting("fee")-paid;label("واحد "+i+" | پرداخت: "+money(paid)+"\n"+(diff>0?"بدهی: "+money(diff):diff<0?"مازاد پرداخت: "+money(-diff):"تسویه"),18);}button("بازگشت",()->home());}
 void managementMenu(){page("مدیریت و ویرایش هزینه‌ها");caption(root,"انتخاب نوع تراکنش • همه ماه‌ها",16,gold,true);LinearLayout row=tileRow(root);tileAction(row,"هزینه‌های پرداخت‌شده ساختمان",()->openManagedHistory(2));tileAction(row,"دریافت شارژ ماهیانه واحدها",()->openManagedHistory(1));button("بازگشت",()->home());}
 String historyFrom="",historyTo="";int historyFilter=0;boolean historyManaged=false;
 boolean fullDate(String s){return s.length()==10&&dateOk(s);}
 boolean validBound(String s){return s.isEmpty()||validMonth(s)||fullDate(s);}
 int monthLastDay(String s){Calendar c=Calendar.getInstance(new ULocale("fa_IR@calendar=persian"));c.clear();c.set(Integer.parseInt(s.substring(0,4)),Integer.parseInt(s.substring(5,7))-1,1);return c.getActualMaximum(Calendar.DAY_OF_MONTH);}
 String lowerDate(String s){return s.length()==7?s+"/01":s;}
 String upperDate(String s){return s.length()==7?s+"/"+String.format(Locale.US,"%02d",monthLastDay(s)):s;}
 void openHistory(int filter){historyManaged=false;historyFilter=filter;historyFrom="";historyTo="";history();}
 void openManagedHistory(int filter){historyManaged=true;historyFilter=filter;historyFrom="";historyTo="";history();}
 void history(){
  page(historyManaged?(historyFilter==2?"هزینه‌های پرداخت‌شده ساختمان":"دریافت شارژ ماهیانه واحدها"):"ریز تراکنش‌ها");
  caption(root,"بازه گزارش شمسی • سال/ماه/روز",15,gold,true);
  EditText from=dateField(root,"از تاریخ (1405/01/01)",historyFrom),to=dateField(root,"تا تاریخ (1405/12/29)",historyTo);
  caption(root,"برای گزارش ماهانه، سال/ماه هم قابل قبول است.",13,muted,false);
  button("اعمال بازه",()->{String f=digits(from.getText().toString()),t=digits(to.getText().toString());if(!validBound(f)||!validBound(t)||(!f.isEmpty()&&!t.isEmpty()&&lowerDate(f).compareTo(upperDate(t))>0)){toast("بازه نامعتبر؛ تاریخ شمسی را بررسی کنید");return;}historyFrom=f;historyTo=t;history();});
  button("نمایش همه تاریخ‌ها",()->{historyFrom="";historyTo="";history();});
  java.util.ArrayList<String> parameters=new java.util.ArrayList<>();String fm=historyFrom.isEmpty()?"0000/01":historyFrom.substring(0,7),tm=historyTo.isEmpty()?"9999/12":historyTo.substring(0,7);
  parameters.add(fm);parameters.add(tm);String range="month>=? AND month<=?";
  if(fullDate(historyFrom)&&!historyFrom.endsWith("/01")){range+=" AND (month>? OR txdate>=?)";parameters.add(fm);parameters.add(historyFrom);}
  if(fullDate(historyTo)&&Integer.parseInt(historyTo.substring(8))!=monthLastDay(historyTo)){range+=" AND (month<? OR txdate<=?)";parameters.add(tm);parameters.add(historyTo);}
  String[] args=parameters.toArray(new String[0]);long income=amount(range+" AND kind=1",args),cost=amount(range+" AND kind=0",args);
  if(historyManaged){if(historyFilter==1){long charges=amount(range+" AND kind=1 AND unit>0",args);metric(root,"جمع شارژ دریافتی واحدها",charges,green);}else metric(root,"جمع هزینه‌های پرداخت‌شده",cost,red);}else{metric(root,"دریافتی‌ها (شارژ و وصول بدهی)",income,green);metric(root,"هزینه‌های پرداخت‌شده",cost,red);}
  if(parameters.size()>2)caption(root,"در بازه‌های روزانه، تراکنش‌های قدیمی فاقد روز دقیق در ماه مرزی ممکن است نمایش داده نشوند. برای مشاهده آن‌ها فیلتر ماهانه را انتخاب کنید.",13,muted,false);
  if(!historyManaged){caption(root,"نمایش به تفکیک نوع تراکنش",15,gold,true);
  String[] types={"همه تراکنش‌ها","دریافتی‌ها","هزینه‌ها"};Spinner filter=new Spinner(this);styleSpinner(filter,types);root.addView(filter);filter.setSelection(historyFilter);filter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(pos!=historyFilter){historyFilter=pos;history();}}public void onNothingSelected(AdapterView<?> p){}});}
  if(historyFilter==0||historyFilter==1)historyGroup(historyManaged?"شارژ ماهیانه واحدها":"دریافتی‌ها",historyManaged?"kind=1 AND unit>0":incomeType,range,args,green);
  if(historyFilter==0||historyFilter==2)historyGroup("هزینه‌ها","kind=0",range,args,red);
  if(!historyManaged){section("گزارش تصویری بازه انتخابی");infographic(root,income,cost);}
  button("بازگشت",()->{if(historyManaged)managementMenu();else home();});
 }
 void historyGroup(String title,String type,String range,String[] args,int color){
  section(title);String lastMonth="";boolean any=false;
  try(Cursor c=db.rawQuery("SELECT id,kind,unit,amount,note,month,txdate FROM tx WHERE "+range+" AND "+type+" ORDER BY month DESC,txdate DESC,unit ASC,id DESC",args)){while(c.moveToNext()){
   any=true;long id=c.getLong(0);int kind=c.getInt(1),unit=c.getInt(2);String note=c.getString(4),mo=c.getString(5);
   if(!java.util.Objects.equals(mo,lastMonth)){caption(root,"ماه "+mo,16,muted,true);lastMonth=mo;}
   LinearLayout box=panel(root);caption(box,kind==0?"هزینه":unit>0?"شارژ واحد "+unit:"دریافتی / وصول بدهی",15,muted,true);caption(box,money(c.getLong(3)),21,color,true);caption(box,c.isNull(6)||c.getString(6).isEmpty()?"ماه: "+mo+" (روز ثبت نشده)":"تاریخ: "+c.getString(6),15,muted,false);if(note!=null&&!note.trim().isEmpty())caption(box,note,15,ink,false);
   if(val("SELECT COUNT(*) FROM receipts WHERE txid=?",""+id)>0)action(box,"مشاهده تصویر رسید",blue,()->showReceipt(id));
   if(kind==0)action(box,"ویرایش هزینه",green,()->editExpense(id));else if(unit>0&&(note==null||!note.startsWith("وصول بدهی #")))action(box,"ویرایش شارژ",green,()->editCharge(id));
   if(note!=null&&note.startsWith("وصول بدهی #"))continue;
   action(box,"حذف تراکنش",red,()->new AlertDialog.Builder(this).setMessage("تراکنش حذف شود؟").setPositiveButton("حذف",(d,w)->{db.beginTransaction();try{db.delete("receipts","txid=?",new String[]{""+id});db.delete("tx","id=?",new String[]{""+id});db.setTransactionSuccessful();}finally{db.endTransaction();}history();}).setNegativeButton("لغو",null).show());
  }}if(!any)caption(root,"تراکنشی در این بازه ثبت نشده است.",15,muted,false);
 }
 void settings(){page("تنظیمات");EditText u=settingInput("تعداد واحدهای ساختمان",""+setting("units"),false),f=settingInput("مبلغ شارژ ماهانه هر واحد",""+setting("fee"),true),o=settingInput("موجودی اولیه صندوق",""+setting("opening"),true);button("ذخیره",()->{try{long units=number(u),fee=number(f),opening=number(o);if(units<1||units>200||fee>1000000000000L||opening>1000000000000L)throw new IllegalArgumentException();db.beginTransaction();try{db.execSQL("UPDATE settings SET v=? WHERE k='units'",new Object[]{units});db.execSQL("UPDATE settings SET v=? WHERE k='fee'",new Object[]{fee});db.execSQL("UPDATE settings SET v=? WHERE k='opening'",new Object[]{opening});db.setTransactionSuccessful();}finally{db.endTransaction();}home();}catch(Exception e){toast("مقادیر نامعتبر");}});button("بازگشت",()->home());}

 String[] keys={"owner","ownerPhone","resident","phone","arrival","departure","contract","people","floor","parking","storage","notes"};
 String[] hints={"نام مالک","موبایل مالک","نام ساکن / مستأجر","موبایل ساکن","تاریخ ورود شمسی","تاریخ تخلیه شمسی","پایان قرارداد شمسی","تعداد ساکنان","طبقه","پارکینگ","انباری","توضیحات"};
 String[] statuses={"مالک ساکن","مستأجر","خالی"};
 String get(Cursor c,String key){String v=c.getString(c.getColumnIndexOrThrow(key));return v==null?"":v;}
 String today(){Calendar c=Calendar.getInstance(new ULocale("fa_IR@calendar=persian"));return String.format(Locale.US,"%04d/%02d/%02d",c.get(1),c.get(2)+1,c.get(5));}
 String digits(String s){StringBuilder b=new StringBuilder();for(char c:s.trim().toCharArray()){int d=Character.digit(c,10);b.append(d<0?c:(char)('0'+d));}return b.toString();}
 boolean dateOk(String s){if(s.isEmpty())return true;if(!s.matches("[0-9]{4}/[0-9]{2}/[0-9]{2}"))return false;try{String[] a=s.split("/");Calendar c=Calendar.getInstance(new ULocale("fa_IR@calendar=persian"));c.clear();c.setLenient(false);c.set(Integer.parseInt(a[0]),Integer.parseInt(a[1])-1,Integer.parseInt(a[2]));c.getTimeInMillis();return true;}catch(Exception e){return false;}}
 void residentList(){page("مدیریت واحدها و ساکنان");for(int i=1;i<=setting("units");i++){final int u=i;String info="ثبت نشده";try(Cursor c=db.rawQuery("SELECT * FROM residents WHERE unit=? AND closed=0 ORDER BY id DESC LIMIT 1",new String[]{""+u})){if(c.moveToFirst())info=get(c,"status")+" | "+get(c,"resident")+" | مالک: "+get(c,"owner");}label("واحد "+u+" — "+info,18);button("پرونده واحد "+u,()->residentDetails(u));}button("بازگشت",()->home());}
 void residentDetails(int u){page("پرونده واحد "+u);boolean active=false;try(Cursor c=db.rawQuery("SELECT * FROM residents WHERE unit=? ORDER BY closed,id DESC",new String[]{""+u})){while(c.moveToNext()){final long id=c.getLong(c.getColumnIndexOrThrow("id"));boolean current=c.getInt(c.getColumnIndexOrThrow("closed"))==0;active|=current;StringBuilder t=new StringBuilder(current?"سکونت فعلی":"سابقه سکونت");t.append(" | ").append(get(c,"status"));for(int j=0;j<keys.length;j++)if(!get(c,keys[j]).isEmpty())t.append("\n").append(hints[j]).append(": ").append(get(c,keys[j]));label(t.toString(),17);button("ویرایش اطلاعات",()->residentEdit(u,id));if(current)button("ثبت تخلیه و بایگانی",()->closeResident(u,id));}}if(!active)button("ثبت ساکن جدید",()->residentEdit(u,0));button("بازگشت",()->residentList());}
 void closeResident(int u,long id){EditText e=new EditText(this);e.setText(today());new AlertDialog.Builder(this).setTitle("تاریخ تخلیه شمسی").setView(e).setPositiveButton("ثبت",(d,w)->{String date=digits(e.getText().toString());String arrival="";try(Cursor c=db.rawQuery("SELECT arrival FROM residents WHERE id=?",new String[]{""+id})){if(c.moveToFirst())arrival=c.getString(0);}if(date.isEmpty()||!dateOk(date)||(arrival!=null&&!arrival.isEmpty()&&date.compareTo(arrival)<0)){toast("تاریخ تخلیه نامعتبر");return;}db.execSQL("UPDATE residents SET closed=1,departure=? WHERE id=?",new Object[]{date,id});residentDetails(u);}).setNegativeButton("لغو",null).show();}
 void residentEdit(int u,long id){page("اطلاعات واحد "+u);String[] values=new String[keys.length];java.util.Arrays.fill(values,"");int selected=0;boolean archived=false;if(id!=0){try(Cursor c=db.rawQuery("SELECT * FROM residents WHERE id=?",new String[]{""+id})){if(c.moveToFirst()){for(int j=0;j<keys.length;j++)values[j]=get(c,keys[j]);for(int j=0;j<statuses.length;j++)if(statuses[j].equals(get(c,"status")))selected=j;archived=c.getInt(c.getColumnIndexOrThrow("closed"))==1;}}}else{values[4]=today();try(Cursor c=db.rawQuery("SELECT * FROM residents WHERE unit=? ORDER BY id DESC LIMIT 1",new String[]{""+u})){if(c.moveToFirst())for(int j:new int[]{0,1,9,10,11})values[j]=get(c,keys[j]);}}
 final boolean old=archived;Spinner sp=new Spinner(this);styleSpinner(sp,statuses);root.addView(sp);sp.setSelection(selected);EditText[] fields=new EditText[keys.length];for(int j=0;j<keys.length;j++){label(hints[j],14);fields[j]=field(root,hints[j],values[j],false);if(j==1||j==3)fields[j].setInputType(InputType.TYPE_CLASS_PHONE);if(j==5&&!old)fields[j].setEnabled(false);}
 button("ذخیره اطلاعات",()->{ContentValues v=new ContentValues();v.put("unit",u);v.put("status",sp.getSelectedItem().toString());String[] data=new String[keys.length];for(int j=0;j<keys.length;j++){data[j]=fields[j].getText().toString().trim();if(j>=4&&j<=6){data[j]=digits(data[j]);if(!dateOk(data[j])){toast("تاریخ نامعتبر: "+hints[j]);return;}}v.put(keys[j],data[j]);}if(!data[5].isEmpty()&&!data[4].isEmpty()&&data[5].compareTo(data[4])<0){toast("تاریخ تخلیه قبل از ورود است");return;}if(old&&data[5].isEmpty()){toast("تاریخ تخلیه را وارد کنید");return;}if(id==0){if(val("SELECT COUNT(*) FROM residents WHERE unit=? AND closed=0",""+u)>0){toast("ابتدا سکونت قبلی را بایگانی کنید");return;}db.insertOrThrow("residents",null,v);}else db.update("residents",v,"id=?",new String[]{""+id});residentDetails(u);});button("بازگشت",()->residentDetails(u));}

 final String[] backupTables={"settings","tx","residents","debts","receipts","expense_categories"};
 void backupPage(){page("پشتیبان‌گیری و بازیابی");label("فایل پشتیبان شامل اطلاعات شخصی و مالی است. آن را در محل امن نگهداری کنید. بازیابی جایگزین تمام داده‌های فعلی می‌شود.",17);button("ذخیره مستقیم در دانلودها",()->directBackup());button("بازیابی مستقیم از دانلودها",()->directRestore());button("بازگشت",()->home());}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==803)pickingExternal=false;if(!authenticated)return;if(result!=RESULT_OK||data==null||data.getData()==null)return;try{if(request==803){try{readReceipt(data.getData());}catch(Exception | OutOfMemoryError e){toast("خطای تصویر؛ تصویر کوچک‌تر انتخاب کنید");}return;}if(request==801){org.json.JSONObject out=new org.json.JSONObject();out.put("format","Mahmood-building-1");db.beginTransaction();try{for(String table:backupTables){org.json.JSONArray rows=new org.json.JSONArray();try(Cursor c=db.rawQuery("SELECT * FROM "+table,null)){while(c.moveToNext()){org.json.JSONObject row=new org.json.JSONObject();for(int j=0;j<c.getColumnCount();j++){Object value=c.isNull(j)?org.json.JSONObject.NULL:c.getType(j)==Cursor.FIELD_TYPE_INTEGER?Long.valueOf(c.getLong(j)):c.getString(j);row.put(c.getColumnName(j),value);}rows.put(row);}}out.put(table,rows);}db.setTransactionSuccessful();}finally{db.endTransaction();}try(java.io.OutputStream stream=getContentResolver().openOutputStream(data.getData(),"wt")){if(stream==null)throw new java.io.IOException();stream.write(out.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}toast("فایل پشتیبان ذخیره شد");}else if(request==802){java.io.ByteArrayOutputStream buf=new java.io.ByteArrayOutputStream();try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){if(in==null)throw new java.io.IOException();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(buf.size()+n>80000000)throw new java.io.IOException();buf.write(b,0,n);}}org.json.JSONObject obj=new org.json.JSONObject(buf.toString("UTF-8"));if(!"Mahmood-building-1".equals(obj.getString("format")))throw new IllegalArgumentException();db.beginTransaction();try{for(String table:backupTables){org.json.JSONArray rows=obj.optJSONArray(table);if(rows==null){if(table.equals("debts")||table.equals("receipts")||table.equals("expense_categories"))rows=new org.json.JSONArray();else throw new IllegalArgumentException();}db.delete(table,null,null);java.util.HashSet<String> cols=new java.util.HashSet<>();try(Cursor c=db.rawQuery("SELECT * FROM "+table+" LIMIT 0",null)){java.util.Collections.addAll(cols,c.getColumnNames());}for(int j=0;j<rows.length();j++){org.json.JSONObject row=rows.getJSONObject(j);ContentValues v=new ContentValues();for(String col:cols){Object x=(table.equals("tx")&&col.equals("txdate")&&!row.has(col))?org.json.JSONObject.NULL:row.get(col);if(x==org.json.JSONObject.NULL)v.putNull(col);else if(x instanceof Number)v.put(col,((Number)x).longValue());else if(x instanceof String)v.put(col,(String)x);else throw new IllegalArgumentException();}if(table.equals("tx")&&(v.getAsLong("amount")==null||v.getAsLong("amount")<=0||v.getAsInteger("kind")==null||v.getAsInteger("kind")<0||v.getAsInteger("kind")>1))throw new IllegalArgumentException();if(table.equals("tx")){String date=v.getAsString("txdate");if(date!=null&&!date.isEmpty()&&(!fullDate(date)||!date.substring(0,7).equals(v.getAsString("month"))))throw new IllegalArgumentException();}if(table.equals("expense_categories")&&!validCategoryText(v.getAsString("name")))throw new IllegalArgumentException();db.insertOrThrow(table,null,v);}}ensureExpenseCategories();if(val("SELECT COUNT(*) FROM settings WHERE k IN ('units','fee','opening')")!=3||setting("units")<1||setting("units")>200||setting("fee")<0||setting("opening")<0)throw new IllegalArgumentException();db.setTransactionSuccessful();}finally{db.endTransaction();}toast("اطلاعات بازیابی شد");home();}}catch(Exception e){toast("خطای پشتیبان‌گیری: "+e.getClass().getSimpleName()+" - "+e.getMessage());}}

 String pendingImage; TextView receiptStatus;
 void openingBalance(){page("موجودی قبلی حساب");label("مبلغ موجودی قبل از شروع ثبت تراکنش‌ها را وارد کنید؛ شارژهای ثبت شده را دوباره در این مبلغ حساب نکنید.",16);LinearLayout balance=panel(root);EditText e=amountField(balance,"مبلغ موجودی قبلی حساب",""+setting("opening"));button("ذخیره",()->{try{long a=number(e);if(a>1000000000000L)throw new IllegalArgumentException();db.execSQL("UPDATE settings SET v=? WHERE k='opening'",new Object[]{a});home();}catch(Exception x){toast("مبلغ نامعتبر");}});button("بازگشت",()->home());}
 void debts(){page("مدیریت بدهکاران");label("کل مطالبات: "+money(val("SELECT COALESCE(SUM(amount-paid),0) FROM debts")),22);button("ثبت بدهی جدید",()->debtEntry());try(Cursor c=db.rawQuery("SELECT * FROM debts ORDER BY (amount=paid),id DESC",null)){while(c.moveToNext()){final long id=c.getLong(0),amount=c.getLong(4),paid=c.getLong(6);final int unit=c.getInt(1);label("واحد "+unit+" | "+c.getString(2)+"\nبابت: "+c.getString(3)+"\nتاریخ: "+c.getString(5)+"\nاصل بدهی: "+money(amount)+" | مانده: "+money(amount-paid),17);if(amount>paid)button("ثبت وصول بدهی",()->collectDebt(id,unit,amount-paid));else label("تسویه شده",16);}}button("بازگشت",()->home());}
 void debtEntry(){page("ثبت بدهی");Spinner sp=new Spinner(this);String[] opts=new String[(int)setting("units")];for(int i=0;i<opts.length;i++)opts[i]="واحد "+(i+1);styleSpinner(sp,opts);root.addView(sp);EditText name=field(root,"نام بدهکار","",false),reason=field(root,"علت بدهی","",false),amount=amountField(root,"مبلغ بدهی",""),date=dateField(root,"تاریخ شمسی",today());button("ذخیره بدهی",()->{try{long a=number(amount);String d=digits(date.getText().toString()),why=reason.getText().toString().trim();if(a<=0||a>1000000000000L||d.isEmpty()||!dateOk(d)||why.isEmpty())throw new IllegalArgumentException();db.execSQL("INSERT INTO debts(unit,name,reason,amount,date) VALUES(?,?,?,?,?)",new Object[]{sp.getSelectedItemPosition()+1,name.getText().toString(),why,a,d});debts();}catch(Exception e){toast("مبلغ، تاریخ یا علت بدهی نامعتبر");}});button("بازگشت",()->debts());}
 void collectDebt(long id,int unit,long remaining){
  LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(18),dp(10),dp(18),dp(10));EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setHint("مبلغ به تومان");e.setText(""+remaining);form.addView(e);formatAmount(e,""+remaining);EditText when=new EditText(this);when.setHint("تاریخ شمسی 1405/09/17");when.setText(today());when.setSingleLine(true);form.addView(when);
  new AlertDialog.Builder(this).setTitle("ثبت وصول بدهی (تومان)").setView(form).setPositiveButton("ثبت",(d,w)->{try{long a=number(e);String date=digits(when.getText().toString());if(a<=0||a>remaining||!fullDate(date))throw new IllegalArgumentException();db.beginTransaction();try{db.execSQL("UPDATE debts SET paid=paid+? WHERE id=?",new Object[]{a,id});db.execSQL("INSERT INTO tx(kind,unit,amount,month,note,txdate) VALUES(1,0,?,?,?,?)",new Object[]{a,date.substring(0,7),"وصول بدهی #"+id+" | واحد "+unit,date});db.setTransactionSuccessful();}finally{db.endTransaction();}debts();}catch(Exception x){toast("مبلغ یا تاریخ نامعتبر");}}).setNegativeButton("لغو",null).show();
 }
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(authenticated)importShared(i);else pendingShared=i;}
 void importShared(Intent i){if(i==null)return;android.net.Uri uri=null;if(Intent.ACTION_SEND.equals(i.getAction()))uri=i.getParcelableExtra(Intent.EXTRA_STREAM);else if(Intent.ACTION_VIEW.equals(i.getAction()))uri=i.getData();if(uri==null)return;final android.net.Uri u=uri;new AlertDialog.Builder(this).setTitle("بازیابی فایل پشتیبان").setMessage("تمام اطلاعات فعلی جایگزین می‌شود. ادامه؟").setPositiveButton("بازیابی",(d,w)->{Intent data=new Intent();data.setData(u);onActivityResult(802,RESULT_OK,data);}).setNegativeButton("لغو",null).show();}
 void directRestore(){try{if(android.os.Build.VERSION.SDK_INT<29){toast("نیازمند اندروید ۱۰ یا بالاتر");return;}java.util.ArrayList<String> names=new java.util.ArrayList<>();java.util.ArrayList<android.net.Uri> uris=new java.util.ArrayList<>();android.net.Uri base=android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;try(Cursor c=getContentResolver().query(base,new String[]{"_id","_display_name"},"relative_path=? AND _display_name LIKE ?",new String[]{"Download/Mahmood/","Mahmood-backup-%"},"date_added DESC")){if(c!=null)while(c.moveToNext()){names.add(c.getString(1));uris.add(ContentUris.withAppendedId(base,c.getLong(0)));}}if(names.isEmpty()){toast("فایل قابل دسترسی یافت نشد؛ از فایل‌های من، بکاپ قبلی را با گزینه اشتراک‌گذاری به مدیریت ساختمان ارسال کنید");return;}new AlertDialog.Builder(this).setTitle("انتخاب فایل پشتیبان").setItems(names.toArray(new String[0]),(d,w)->new AlertDialog.Builder(this).setMessage("اطلاعات فعلی با فایل "+names.get(w)+" جایگزین شود؟").setPositiveButton("بازیابی",(a,b)->{Intent i=new Intent();i.setData(uris.get(w));onActivityResult(802,RESULT_OK,i);}).setNegativeButton("لغو",null).show()).setNegativeButton("بازگشت",null).show();}catch(Exception e){toast("خطای بازیابی مستقیم: "+e.getClass().getSimpleName());}}
 void directBackup(){android.net.Uri uri=null;try{if(android.os.Build.VERSION.SDK_INT<29){toast("ذخیره مستقیم نیازمند اندروید ۱۰ یا بالاتر است");return;}ContentValues v=new ContentValues();v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME,"Mahmood-backup-"+today().replace('/','-')+"-"+System.currentTimeMillis()+".json");v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE,"application/json");v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,"Download/Mahmood");v.put(android.provider.MediaStore.MediaColumns.IS_PENDING,1);uri=getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new java.io.IOException();org.json.JSONObject out=new org.json.JSONObject();out.put("format","Mahmood-building-1");db.beginTransaction();try{for(String table:backupTables){org.json.JSONArray rows=new org.json.JSONArray();try(Cursor c=db.rawQuery("SELECT * FROM "+table,null)){while(c.moveToNext()){org.json.JSONObject row=new org.json.JSONObject();for(int j=0;j<c.getColumnCount();j++){Object value=c.isNull(j)?org.json.JSONObject.NULL:c.getType(j)==Cursor.FIELD_TYPE_INTEGER?Long.valueOf(c.getLong(j)):c.getString(j);row.put(c.getColumnName(j),value);}rows.put(row);}}out.put(table,rows);}db.setTransactionSuccessful();}finally{db.endTransaction();}try(java.io.OutputStream stream=getContentResolver().openOutputStream(uri)){if(stream==null)throw new java.io.IOException();stream.write(out.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}ContentValues done=new ContentValues();done.put(android.provider.MediaStore.MediaColumns.IS_PENDING,0);getContentResolver().update(uri,done,null,null);toast("بکاپ در Download/Mahmood ذخیره شد");}catch(Exception e){if(uri!=null)try{getContentResolver().delete(uri,null,null);}catch(Exception ignored){}toast("خطای ذخیره مستقیم: "+e.getClass().getSimpleName());}}
 void pickReceipt(){try{Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);pickingExternal=true;startActivityForResult(i,803);}catch(Exception e){pickingExternal=false;toast("خطای انتخاب تصویر: "+e.getClass().getSimpleName());}}
 void readReceipt(android.net.Uri uri)throws Exception{android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;try(java.io.InputStream in=getContentResolver().openInputStream(uri)){android.graphics.BitmapFactory.decodeStream(in,null,o);}if(o.outWidth<=0||o.outHeight<=0)throw new java.io.IOException();o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1000)o.inSampleSize*=2;o.inJustDecodeBounds=false;android.graphics.Bitmap b;try(java.io.InputStream in=getContentResolver().openInputStream(uri)){b=android.graphics.BitmapFactory.decodeStream(in,null,o);}if(b==null)throw new java.io.IOException();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();b.compress(android.graphics.Bitmap.CompressFormat.JPEG,75,out);b.recycle();pendingImage=android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);if(receiptStatus!=null)receiptStatus.setText("تصویر رسید انتخاب شد");}
 void showReceipt(long id){try(Cursor c=db.rawQuery("SELECT image FROM receipts WHERE txid=?",new String[]{""+id})){if(c.moveToFirst()){byte[] bytes=android.util.Base64.decode(c.getString(0),android.util.Base64.DEFAULT);ImageView image=new ImageView(this);image.setAdjustViewBounds(true);image.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length));new AlertDialog.Builder(this).setTitle("تصویر رسید").setView(image).setPositiveButton("بستن",null).show();}}catch(Exception e){toast("تصویر قابل نمایش نیست");}}
 @Override public void onBackPressed(){if(!authenticated)finishAndRemoveTask();else home();}
}
