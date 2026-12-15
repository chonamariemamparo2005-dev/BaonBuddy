package ph.edu.itmsd.mobile;

import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Intent;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static ph.edu.itmsd.mobile.Ui.*;

final class LoginScreen {
    static final int UNLOCK=31;
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor();
    private final MainActivity ui;
    private final BaonDatabase db;
    private EditText email,password,repeat;
    private TextView submit,switchMode,message;
    private ProgressBar spinner;
    private boolean pending;
    boolean signup;

    LoginScreen(MainActivity ui,BaonDatabase db){this.ui=ui;this.db=db;}

    void show(boolean create){
        signup=create;
        String address=email==null?"":email.getText().toString();
        ui.reset();
        ui.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ui.actions.setVisibility(View.GONE);
        ui.tabs.setVisibility(View.GONE);
        ui.image(ui.header,R.drawable.buddy,40,0);
        ui.space(ui.header,6);
        ui.txt(ui.header,"BaonBuddy",23,INK,true,0);

        LinearLayout hero=ui.card(ui.body,PINE,5);
        LinearLayout row=ui.box(hero,true,0);
        LinearLayout copy=ui.box(row,false,0);ui.grow(copy);
        ui.txt(copy,create?"Create account":"Welcome back",25,WHITE,true,0);
        ui.txt(copy,create?"Keep your weekly budget in one place.":"Log in to check your baon.",15,LIME,false,7);
        if(ui.getResources().getConfiguration().screenWidthDp>=350){
            ui.space(row,8);ui.image(row,R.drawable.buddy,72,0);
        }
        email=ui.field("Email","you@example.com",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,255);
        email.setText(address);
        email.setAutofillHints(create?"newUsername":View.AUTOFILL_HINT_USERNAME);
        password=passwordField("Password",create?"At least 8 characters":"Your password");
        repeat=create?passwordField("Confirm password","Enter your password again"):null;
        EditText last=create?repeat:password;
        last.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        last.setOnEditorActionListener((v,action,event)->{
            if(action!=EditorInfo.IME_ACTION_DONE)return false;
            validate();return true;
        });
        message=ui.txt(ui.body,"",15,RED,true,10);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        message.setVisibility(View.GONE);
        spinner=ui.add(ui.body,new ProgressBar(ui),32,32,0,12);
        ((LinearLayout.LayoutParams)spinner.getLayoutParams()).gravity=Gravity.CENTER_HORIZONTAL;
        spinner.setVisibility(View.GONE);
        ui.space(ui.body,10);
        submit=ui.button(ui.body,create?"Sign up":"Log in",PINE,WHITE,this::validate);
        switchMode=ui.button(ui.body,create?"Already registered? Log in":"New here? Sign up",MINT,PINE,()->show(!create));
        ui.note(ui.body,create?"Accounts and records stay on this phone. Use a unique password. There is no email recovery or cloud backup.":"Use an account created on this phone. You can log in offline.");
        if(create&&db.hasLegacy())ui.note(ui.body,"Upgrading? The first account keeps this phone’s existing BaonBuddy data.");
    }

    private EditText passwordField(String label,String hint){
        EditText field=ui.field(label,hint,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD,129);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|EditorInfo.IME_ACTION_NEXT);
        field.setAutofillHints(signup?"newPassword":View.AUTOFILL_HINT_PASSWORD);
        return field;
    }
    private char[] secret(){
        char[] chars=new char[password.length()];
        password.getText().getChars(0,chars.length,chars,0);
        return chars;
    }
    private void invalid(EditText field,String reason){
        field.requestFocus();field.setError(reason);
    }
    private void validate(){
        if(pending)return;
        message.setVisibility(View.GONE);
        String address=Passwords.normalize(email.getText().toString());
        if(address.length()>254||!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){
            invalid(email,"Enter a valid email address.");return;
        }
        char[] chars=secret();
        boolean valid=Passwords.valid(chars);
        Arrays.fill(chars,'\0');
        if(!valid){invalid(password,"Use 8 to 128 characters, including a non-space character.");return;}
        if(signup&&!TextUtils.equals(password.getText(),repeat.getText())){
            invalid(repeat,"Passwords don’t match.");return;
        }
        if(signup&&db.hasLegacy()){
            new AlertDialog.Builder(ui).setTitle("Keep your existing records?")
                .setMessage("Create the first account only if this is your data. Your previous weeks, chats and saved Gemini key will belong to "+address+".")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->unlock()).show();
        }else authenticate(false);
    }
    private void unlock(){
        KeyguardManager manager=ui.getSystemService(KeyguardManager.class);
        if(!manager.isDeviceSecure()){authenticate(true);return;}
        Intent intent=manager.createConfirmDeviceCredentialIntent("BaonBuddy","Unlock to move your existing records.");
        if(intent==null){error("Couldn’t confirm the device lock. Try again.");return;}
        pending=true;
        ui.startActivityForResult(intent,UNLOCK);
    }
    void unlocked(boolean ok){
        if(!pending)return;
        pending=false;
        if(ok)authenticate(true);
        else error("Import canceled. Your records are unchanged.");
    }
    private void loading(boolean working){
        pending=working;
        for(View field:new View[]{email,password,repeat,submit,switchMode})if(field!=null)field.setEnabled(!working);
        spinner.setVisibility(working?View.VISIBLE:View.GONE);
        submit.setText(working?(signup?"Creating account…":"Logging in…"):(signup?"Sign up":"Log in"));
    }
    private void error(String text){
        message.setText(text);message.setVisibility(View.VISIBLE);
        message.post(()->ui.scroll.smoothScrollTo(0,message.getTop()));
    }
    private void authenticate(boolean confirmed){
        String address=Passwords.normalize(email.getText().toString());
        char[] chars=secret();
        boolean create=signup;
        loading(true);
        WORKER.execute(()->{
            try{
                BaonDatabase.Account result=create?db.register(address,chars,confirmed):db.login(address,chars);
                ui.runOnUiThread(()->complete(result,create?"This email is registered on this phone. Log in instead.":"Email or password is incorrect."));
            }catch(Exception failure){
                ui.runOnUiThread(()->complete(null,"Couldn’t open your account. Check phone storage and try again."));
            }finally{Arrays.fill(chars,'\0');}
        });
    }
    private void complete(BaonDatabase.Account account,String failure){
        if(ui.isDestroyed()||ui.isFinishing())return;
        loading(false);
        password.setText("");
        if(repeat!=null)repeat.setText("");
        if(account==null){error(failure);return;}
        ui.enter(account,null);
    }
    void back(){
        if(pending)return;
        if(signup)show(false);else ui.finish();
    }
}
