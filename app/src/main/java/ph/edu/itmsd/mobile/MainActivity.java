package ph.edu.itmsd.mobile;

import android.app.*;
import android.content.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.math.BigDecimal;
import org.json.*;
import static ph.edu.itmsd.mobile.Ledger.*;

public final class MainActivity extends Ui {
    private static final String[] PAGES={"Today","History","Coach","Settings","Add expense","Weekly allowance","Gemini key"};
    private static final int[] NAV={R.drawable.ic_home,R.drawable.ic_history,R.drawable.ic_coach,R.drawable.ic_settings};
    private static final int HOME=0,HISTORY=1,COACH=2,SETTINGS=3,FORM=4,BUDGET=5,KEY=6;
    private int page,origin,editing=-1,job;
    private boolean demo,busy,offline;
    private LocalDate today,date,history;
    private SharedPreferences prefs;
    private BaonDatabase db;
    private BaonDatabase.Account account;
    private BaonDatabase.Store data;
    private LoginScreen login;
    private WeekStore week;
    private Ledger book;
    private Vault vault;
    private EditText amountField,nameField;
    private String error="",draft="";
    private boolean chatMode=true;
    private int selectedCategory=-1;

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        init();
        db=BaonDatabase.get(this);
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::back);
        BaonDatabase.Account retained=(BaonDatabase.Account)getLastNonConfigurationInstance();
        if(retained==null){
            login=new LoginScreen(this,db);
            login.show(saved!=null&&saved.getBoolean("signup"));
        }else enter(retained,saved);
    }
    // Keep the session across rotation only. A cold start always requires credentials.
    @Override public Object onRetainNonConfigurationInstance(){return account;}
    @Override protected void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(request==LoginScreen.UNLOCK&&login!=null)login.unlocked(result==RESULT_OK);
    }
    void enter(BaonDatabase.Account user,Bundle saved){
        login=null;account=user;
        prefs=getSharedPreferences(user.namespace("options"),MODE_PRIVATE);
        vault=new Vault(getSharedPreferences(user.namespace("vault"),MODE_PRIVATE));
        demo=prefs.getBoolean("demo",false);
        load();
        if(saved!=null && saved.getLong("owner")==user.id && today.toString().equals(saved.getString("today")) && demo==saved.getBoolean("demo")){
            page=saved.getInt("page"); origin=saved.getInt("origin"); editing=saved.getInt("editing");
            date=LocalDate.parse(saved.getString("date"));history=LocalDate.parse(saved.getString("history"));
            offline=saved.getBoolean("offline");
            chatMode=saved.getBoolean("chatMode",true);draft=saved.getString("draft","");
            selectedCategory=saved.getInt("category",-1);
            if(saved.getBoolean("busy"))error="Request interrupted. Try again.";
        }
        draw();
        if(saved!=null && (page==FORM||page==BUDGET)){
            amountField.setText(saved.getString("amount",""));
            if(page==FORM)nameField.setText(saved.getString("name",""));
        }
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        if(account==null){out.putBoolean("signup",login.signup);return;}
        out.putLong("owner",account.id);
        out.putBoolean("chatMode",chatMode);out.putString("draft",draft);out.putInt("category",selectedCategory);
        out.putString("today",today.toString());out.putBoolean("demo",demo);out.putInt("page",page);
        out.putInt("origin",origin);out.putInt("editing",editing);out.putString("date",date.toString());
        out.putString("history",history.toString());out.putBoolean("offline",offline);out.putBoolean("busy",busy);
        if(page==FORM||page==BUDGET)out.putString("amount",value(amountField));
        if(page==FORM)out.putString("name",value(nameField));
    }
    @Override protected void onResume(){super.onResume();if(account!=null)fresh();}
    @Override protected void onDestroy(){job++;super.onDestroy();}
    @Override public void onBackPressed(){back();}
    private void logout(){
        invalidateReview();
        account=null;data=null;week=null;book=null;vault=null;prefs=null;
        nameField=amountField=null;
        draft="";demo=false;chatMode=true;selectedCategory=editing=-1;origin=page=HOME;
        login=new LoginScreen(this,db);
        login.show(false);
    }
    private void back(){
        if(account==null){login.back();return;}
        if(page>=FORM)go(origin);
        else if(page!=HOME)go(HOME);
        else finish();
    }
    private void load(){
        today=date=LocalDate.now();
        data=db.records(account,demo);
        week=new WeekStore(data,today,demo);book=week.ledger;history=week.start;
        page=HOME;editing=-1;chatMode=true;draft="";invalidateReview();
    }
    private void invalidateReview(){job++;busy=false;error="";offline=false;}
    private boolean fresh(){
        if(account==null)return false;
        if(LocalDate.now().equals(today))return true;
        load();draw();toast("A new day has started. Totals refreshed.");return false;
    }
    private void mode(boolean sample){
        demo=sample;prefs.edit().putBoolean("demo",sample).apply();load();draw();
    }
    private void go(int target){
        if(!fresh())return;
        if(target>=FORM)origin=page;
        page=target;draw();
    }
    private void form(int index){
        selectedCategory=index<0?-1:Arrays.asList(CATEGORIES).indexOf(book.items.get(index).category);
        editing=index;date=index<0?today:book.items.get(index).date;go(FORM);
    }
    private String fmt(LocalDate d){return d.format(DateTimeFormatter.ofPattern("MMM d",Locale.US));}
    private String range(LocalDate monday){return fmt(monday)+" – "+fmt(monday.plusDays(6));}
    private String value(EditText e){return e.getText().toString().trim();}
    private void draw(){
        reset();
        if(page==KEY)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(page>=FORM)iconButton(header,R.drawable.ic_back,"Back",this::back);
        if(page==HOME){image(header,R.drawable.buddy,40,0);space(header,6);}
        String title=page==HOME?"BaonBuddy":page==FORM&&editing>=0?"Edit expense":PAGES[page];
        TextView h=txt(header,title,23,INK,true,0);grow(h);
        if(demo){
            TextView d=txt(header,"Demo · Exit",13,PINE,true,0);d.setGravity(Gravity.CENTER);
            d.setBackground(bg(LIME,18));pad(d,12,4);tap(d,()->mode(false));
        }else if(page==HOME){
            iconButton(header,R.drawable.ic_wallet,"Edit allowance",()->go(BUDGET));
        }
        if(page<FORM){
            for(int i=0;i<4;i++){
                int n=i;
                LinearLayout tab=box(tabs,false,0);grow(tab);tab.setGravity(Gravity.CENTER);pad(tab,0,6);
                if(page==n)tab.setBackground(bg(MINT,18));
                image(tab,NAV[n],23,page==n?GREEN:MUTED);
                txt(tab,PAGES[n],12,page==n?PINE:MUTED,true,4).setGravity(Gravity.CENTER);
                tap(tab,()->go(n));tab.setSelected(page==n);
            }
        } else tabs.setVisibility(View.GONE);
        switch(page){
            case HOME:home();break;
            case HISTORY:history();break;
            case FORM:case BUDGET:entryForm();break;
            case COACH:coach();break;
            case SETTINGS:settings();break;
            case KEY:key();break;
        }
        if(actions.getChildCount()==0)actions.setVisibility(View.GONE);
        if(getResources().getConfiguration().screenHeightDp<480 || getResources().getConfiguration().fontScale>1.45f){
            while(actions.getChildCount()>0){
                View action=actions.getChildAt(0);actions.removeViewAt(0);body.addView(action);
            }
            actions.setVisibility(View.GONE);
        }
        root.requestLayout();
    }
    private void home(){
        if(book.budget==0){
            LinearLayout welcome=card(body,PINE,6);
            image(welcome,R.drawable.buddy,104,0);
            txt(welcome,"Make your baon last.",28,WHITE,true,6);
            txt(welcome,"Set a weekly allowance, track daily costs and see how much you can spend through Sunday.",16,WHITE,false,10);
            button(welcome,"Set weekly allowance",LIME,PINE,()->go(BUDGET));
            section("Curious how it works?");
            note(body,"Try five sample expenses in a separate demo. Your personal records stay untouched.");
            button(body,"Explore demo",MINT,PINE,()->mode(true));
            return;
        }
        long spent=book.spent(),left=book.budget-spent;
        LinearLayout hero=card(body,PINE,4);
        LinearLayout summary=box(hero,true,0);
        LinearLayout info=box(summary,false,0);grow(info);
        txt(info,range(week.start),14,0xffceebda,true,0);
        txt(info,left<0?"Over budget":"Left this week",16,WHITE,false,10);
        TextView balance=txt(info,money(Math.abs(left)),34,left<0?PEACH:LIME,true,3);
        balance.setAutoSizeTextTypeUniformWithConfiguration(16,34,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        balance.setMinHeight(dp(46));
        if(getResources().getConfiguration().screenWidthDp>=355)image(summary,R.drawable.buddy,92,0);
        meter(hero,spent,book.budget,left<0?0xffffab89:LIME,0xff41675f,9);
        txt(hero,money(spent)+" spent  /  "+money(book.budget)+" allowance",14,WHITE,false,10);
        tap(hero,()->go(BUDGET));
        LinearLayout pace=box(body,true,12);pace.setBackground(bg(MINT,18));pad(pace,14,13);
        badge(pace,R.drawable.ic_coach,WHITE);
        LinearLayout details=box(pace,false,0);grow(details);
        txt(details,money(book.daily(today))+" per day",18,PINE,true,0);
        txt(details,"Through Sunday, including today",13,GREEN,false,3);
        image(pace,R.drawable.ic_next,20,GREEN);tap(pace,()->go(COACH));
        LinearLayout heading=box(body,true,8);
        grow(txt(heading,"Recent expenses",18,INK,true,0));
        TextView all=txt(heading,"See all",14,GREEN,true,0);all.setGravity(Gravity.CENTER);tap(all,()->go(HISTORY));
        entries(book,3,true);
        primary("＋  Add expense",()->form(-1));
    }
    private void entries(Ledger l,int max,boolean canEdit){
        LinearLayout list=card(body,WHITE,2);pad(list,14,5);
        if(l.items.isEmpty()){
            pad(list,16,18);
            txt(list,"No expenses yet",17,INK,true,0);
            note(list,"Log a meal, a fare or school supplies to get started.");return;
        }
        for(int i=0;i<Math.min(l.items.size(),max);i++){
            final int index=i;
            if(i>0)divider(list);
            Entry e=l.items.get(i);int k=Arrays.asList(CATEGORIES).indexOf(e.category);
            LinearLayout row=box(list,true,0);pad(row,0,11);
            badge(row,ICONS[k],COLORS[k]);
            LinearLayout col=box(row,false,0);grow(col);
            txt(col,e.label,16,INK,true,0);
            txt(col,e.category+"  ·  "+(today.equals(e.date)?"Today":fmt(e.date)),13,MUTED,false,4);
            boolean narrow=getResources().getConfiguration().screenWidthDp<360||getResources().getConfiguration().fontScale>1.18f||money(e.cost).length()>9;
            txt(narrow?col:row,money(e.cost),16,INK,true,narrow?5:0);
            if(canEdit)tap(row,()->form(index));
        }
    }
    private void history(){
        List<LocalDate> weeks=week.weeks();
        int pos=weeks.indexOf(history);
        if(pos<0){history=week.start;pos=0;}
        final int at=pos;
        LinearLayout picker=box(body,true,4);picker.setBackground(bg(WHITE,16));
        if(at+1<weeks.size())iconButton(picker,R.drawable.ic_back,"Earlier week",()->{history=weeks.get(at+1);draw();});
        TextView dateTitle=txt(picker,range(history)+", "+history.plusDays(6).getYear(),16,INK,true,0);
        dateTitle.setGravity(Gravity.CENTER);dateTitle.setMinHeight(dp(52));grow(dateTitle);
        if(at>0)iconButton(picker,R.drawable.ic_next,"Later week",()->{history=weeks.get(at-1);draw();});
        Ledger l=at==0?book:new WeekStore(data,history,demo,true).ledger;
        LinearLayout total=card(body,PINE,14);
        txt(total,"Weekly spending",14,WHITE,false,0);
        txt(total,money(l.spent())+" of "+money(l.budget),23,LIME,true,5);
        meter(total,l.spent(),l.budget,LIME,0xff42665a,8);
        section("All expenses ("+l.items.size()+")");
        note(body,at==0?"Tap a purchase to edit or delete it.":"This past week is read-only.");
        space(body,10);entries(l,LIMIT,at==0);
        if(at==0)primary(book.budget==0?"Set allowance":"＋  Add expense",()->{if(book.budget==0)go(BUDGET);else form(-1);});
    }
    private void entryForm(){
        boolean expense=page==FORM;
        Entry item=expense&&editing>=0?book.items.get(editing):null;
        note(body,expense?"Record one purchase for "+range(week.start)+".":"Your week runs Monday to Sunday. This amount carries forward until you change it.");
        amountField=field(expense?"Amount (₱)":"Allowance (₱)","0.00",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL,10);
        long initial=expense?(item!=null?item.cost:0):book.budget;
        if(initial>0)amountField.setText(BigDecimal.valueOf(initial,2).toPlainString());
        if(expense){
            nameField=field("What did you buy?","e.g. Jeepney fare",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,60);
            if(item!=null)nameField.setText(item.label);
            txt(body,"Purchase date",15,INK,true,16);
            TextView pick=button(body,fmt(date)+"   ·   Change date",WHITE,PINE,()->{});
            pick.setOnClickListener(v->{
                DatePickerDialog dialog=new DatePickerDialog(this,(picker,y,m,d)->{
                    date=LocalDate.of(y,m+1,d);pick.setText(fmt(date)+"   ·   Change date");
                },date.getYear(),date.getMonthValue()-1,date.getDayOfMonth());
                java.time.ZoneId zone=java.time.ZoneId.systemDefault();
                dialog.getDatePicker().setMinDate(week.start.atStartOfDay(zone).toInstant().toEpochMilli());
                dialog.getDatePicker().setMaxDate(today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1);
                dialog.show();
            });
            String[] choices=new String[CATEGORIES.length+1];
            choices[0]="Auto from purchase name";
            System.arraycopy(CATEGORIES,0,choices,1,CATEGORIES.length);
            TextView category=button(body,"Category · "+choices[selectedCategory+1],MINT,PINE,()->{});
            category.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Choose category")
                .setSingleChoiceItems(choices,selectedCategory+1,(dialog,which)->{
                    selectedCategory=which-1;category.setText("Category · "+choices[which]);dialog.dismiss();
                }).show());
            note(body,"Coach uses the saved category. Changes clear the previous chat and review.");
            if(item!=null)button(body,"Delete expense",PEACH,RED,()->new AlertDialog.Builder(this)
                .setTitle("Delete this expense?").setMessage(item.label+" · "+money(item.cost))
                .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,i)->{
                    if(fresh()){book.items.remove(item);commit();}
                }).show());
        } else {
            LinearLayout hint=card(body,MINT,18);
            txt(hint,"Daily guide",17,PINE,true,0);
            note(hint,"BaonBuddy divides what’s left by the days remaining, including today. Past weeks keep their original allowance.");
        }
        primary(expense?"Save expense":"Save allowance",()->{
            if(!fresh())return;
            long cents;
            try{cents=amount(value(amountField));}
            catch(IllegalArgumentException invalid){
                amountField.requestFocus();amountField.setError("Enter 0.01–999999.99 without thousands separators.");return;
            }
            if(!expense)book.budget=cents;
            else{
                String name=value(nameField);
                if(name.isEmpty()){nameField.requestFocus();nameField.setError("Enter a purchase name.");return;}
                if(item==null&&book.items.size()>=LIMIT){toast("This week holds up to "+LIMIT+" purchases.");return;}
                Entry e=new Entry(name,cents,date,selectedCategory<0?guess(name):CATEGORIES[selectedCategory]);
                if(item==null)book.items.add(0,e);else book.items.set(editing,e);
            }
            commit();
        });
    }
    private void commit(){
        invalidateReview();draft="";week.changed();history=week.start;go(origin);
    }
    private void breakdown(){
        section("Where it went");
        LinearLayout panel=card(body,WHITE,10);
        long spent=book.spent();
        for(Map.Entry<String,Long> category:book.totals().entrySet()){
            LinearLayout row=box(panel,true,panel.getChildCount()==0?0:15);
            grow(txt(row,category.getKey(),15,INK,true,0));
            txt(row,money(category.getValue()),15,INK,true,0);
            meter(panel,category.getValue(),spent,GREEN,MINT,7);
        }
    }
    private void plan(String source,String summary,String first,String second){
        LinearLayout result=card(body,PINE,6);
        txt(result,source,13,LIME,true,0);
        txt(result,summary,19,WHITE,true,10);
        section("Two things to try");
        int i=1;
        for(String tip:new String[]{first,second}){
            LinearLayout r=box(body,true,10);r.setBackground(bg(WHITE,18));pad(r,14,14);
            TextView id=txt(r,"0"+(i++),15,PINE,true,0);id.setBackground(bg(LIME,12));pad(id,9,9);space(r,12);
            grow(txt(r,tip,15,INK,false,0));
        }
    }
    private void localPlan(){
        String top=book.totals().keySet().iterator().next();
        String action;
        switch(top){
            case "Food":action="Pack a snack or refill your water bottle before your next class.";break;
            case "Transport":action="Set aside your return fare before spending on extras.";break;
            case "Load":action="Check your data balance before buying the next promo.";break;
            case "School":action="Preview your next document before printing to avoid reprints.";break;
            default:action="Check your biggest purchase and decide if it can wait next week.";
        }
        plan(demo?"DEMO  /  OFFLINE RULES":"OFFLINE  /  LOCAL RULES",
            top+" is your biggest category at "+money(book.totals().get(top))+".",action,
            book.spent()>=book.budget?"Your allowance is used up. Review optional purchases and protect essential costs.":
                "Aim for up to "+money(book.daily(today))+" a day through Sunday. Check again after your next purchase.");
    }
    private boolean usesProjectKey(){
        return !BuildConfig.GEMINI_API_KEY.isEmpty();
    }
    private boolean hasKey(){
        return usesProjectKey() || vault.present();
    }
    private boolean filipino(){return prefs.getBoolean("filipino",false);}
    private void coach(){
        if(!demo){
            coachTabs.setVisibility(View.VISIBLE);
            TextView chat=button(coachTabs,"Chat",chatMode?PINE:WHITE,chatMode?WHITE:GREEN,()->switchCoach(true));
            grow(chat);chat.setSelected(chatMode);
            space(coachTabs,8);
            TextView review=button(coachTabs,"Weekly review",chatMode?WHITE:PINE,chatMode?GREEN:WHITE,()->switchCoach(false));
            grow(review);review.setSelected(!chatMode);
            if(chatMode){chatScreen();return;}
        }
        weeklyReview();
    }
    private void switchCoach(boolean chat){
        if(chat==chatMode)return;
        if(busy){toast("Wait for the reply or dismiss the request first.");return;}
        chatMode=chat;error="";draw();
    }
    private void bubble(String s,boolean mine){
        TextView v=txt(body,s,16,mine?WHITE:INK,false,10);
        v.setBackground(bg(mine?PINE:WHITE,19));pad(v,15,13);
        v.setTextIsSelectable(true);
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();
        lp.width=W;lp.gravity=mine?Gravity.END:Gravity.START;
        if(mine)lp.leftMargin=dp(35);else lp.rightMargin=dp(35);
        v.setContentDescription((mine?"You. ":"Gemini. ")+s);
    }
    private void bottom(){
        scroll.post(()->{if(page==COACH&&chatMode&&!demo)
            scroll.scrollTo(0,Math.max(0,body.getHeight()-scroll.getHeight()));});
    }
    private void chatScreen(){
        if(book.budget==0){
            section("Set your weekly allowance");
            note(body,"Your budget gives the chat a starting point. You can ask questions before adding any purchases.");
            primary("Set allowance",()->go(BUDGET));return;
        }
        long left=book.budget-book.spent();
        LinearLayout summary=box(body,true,6);summary.setBackground(bg(MINT,18));pad(summary,14,12);
        badge(summary,R.drawable.ic_coach,WHITE);
        LinearLayout total=box(summary,false,0);grow(total);
        txt(total,money(Math.abs(left))+(left<0?" over budget":" left"),19,PINE,true,0);
        txt(total,book.items.size()+" purchases  ·  "+range(week.start),13,GREEN,false,4);
        if(!week.chat.isEmpty()&&!busy){
            TextView clear=txt(summary,"Clear",14,GREEN,true,0);clear.setGravity(Gravity.CENTER);
            tap(clear,()->new AlertDialog.Builder(this).setTitle("Clear this chat?")
                .setMessage("Your expenses and weekly review will stay.")
                .setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,i)->{
                    invalidateReview();week.clearChat();week.save();draw();
                }).show());
        }
        if(week.chat.isEmpty()&&!busy&&error.isEmpty()){
            section(filipino()?"Kumusta ang baon mo?":"Ask about your baon");
            note(body,"Gemini sees this week’s entries, your question and up to six recent exchanges. Keep private details out. Changing the ledger starts a new chat.");
            if(hasKey()){
                String[] samples=filipino()?new String[]{"Magkano pa ang natitira?","Saan napunta ang baon ko?","Paano ako makakatipid?"}:
                    new String[]{"How much do I have left?","Where did my money go?","How can I stretch my baon?"};
                for(String sample:samples)button(body,sample,WHITE,GREEN,()->ask(sample));
            }
        }
        for(int i=0;i<week.chat.size();i++)bubble(week.chat.get(i),i%2==0);
        if(!hasKey()){
            note(body,"Connect Gemini to send a message. You can still use offline tips in Weekly review.");
            primary("Connect Gemini",()->go(KEY));return;
        }
        if(busy){
            bubble(draft,true);
            LinearLayout wait=box(body,true,14);
            add(wait,new ProgressBar(this),28,28,0,0);space(wait,12);
            grow(txt(wait,"Gemini is replying…",15,GREEN,true,0));
            primary("Dismiss request",()->{job++;busy=false;draw();});bottom();return;
        }
        if(!error.isEmpty()){
            LinearLayout warning=card(body,PEACH,10);
            txt(warning,error,15,RED,true,0);
            note(warning,"Edit your question or tap Send to retry.");
            if(!usesProjectKey())button(warning,"Check Gemini key",WHITE,PINE,()->go(KEY));
        }
        LinearLayout row=box(actions,true,0);
        EditText input=new EditText(this);
        input.setSingleLine(true);input.setHint(filipino()?"Magtanong tungkol sa baon":"Ask about your budget");
        input.setHintTextColor(MUTED);input.setTextColor(INK);input.setTextSize(16);
        input.setBackground(bg(WHITE,18));pad(input,14,12);input.setMinHeight(dp(54));
        input.setSaveEnabled(false);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(400)});
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        input.setText(draft);input.setSelection(draft.length());
        input.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){draft=s.toString();}
            public void afterTextChanged(android.text.Editable e){}
        });
        input.setOnEditorActionListener((v,action,event)->{
            if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_SEND)return false;
            ask(value(input));return true;
        });
        add(row,input,0,W,1,0);space(row,8);
        TextView send=button(row,"Send",PINE,WHITE,()->ask(value(input)));
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)send.getLayoutParams();
        lp.width=W;lp.topMargin=0;pad(send,18,14);
        if(!week.chat.isEmpty()||!error.isEmpty())bottom();
    }
    private void ask(String question){
        if(busy||!fresh())return;
        if(question.trim().isEmpty()){toast("Type a budget question first.");return;}
        draft=question.trim();
        try{
            requestGemini(Coach.chatRequest(book,today,filipino(),week.chat,draft),true);
        }catch(JSONException invalid){error="Couldn’t prepare your question. Try again.";draw();}
    }
    private void weeklyReview(){
        if(book.items.isEmpty()){
            LinearLayout c=card(body,VIOLET,6);image(c,R.drawable.ic_coach,40,PINE);
            txt(c,"Start with one expense",22,PINE,true,12);
            note(c,"There are no purchases to review. Add one to see suggestions.");
            primary(book.budget==0?"Set allowance":"Add expense",()->{if(book.budget==0)go(BUDGET);else form(-1);});return;
        }
        if(demo){localPlan();breakdown();note(body,"Sample entries only. Exit demo for Gemini reviews.");return;}
        if(busy){
            LinearLayout loading=card(body,MINT,8);
            add(loading,new ProgressBar(this),46,46,0,0);
            txt(loading,"Reviewing this week…",20,PINE,true,12);
            note(loading,"Gemini is reviewing your current categories and preparing two suggestions.");
            button(loading,"Dismiss request",WHITE,PINE,()->{invalidateReview();draw();});
            return;
        }
        if(!error.isEmpty()){
            LinearLayout message=card(body,PEACH,6);txt(message,error,16,RED,true,0);
            if(usesProjectKey())note(message,"To change this key, edit the project .env and rebuild the debug app.");
            else button(message,"Check Gemini key",WHITE,PINE,()->go(KEY));
        }
        boolean cached=week.reviewDay.equals(today.toString())&&!week.review.isEmpty();
        if(offline)localPlan();
        else if(cached){
            try{
                JSONObject result=new JSONObject(week.review);
                JSONArray tips=result.getJSONArray("actions");
                String focus=result.getString("focus");
                if(!book.totals().containsKey(focus))throw new JSONException("Missing category");
                plan("SAVED  /  GEMINI  ·  "+fmt(today)+"  /  "+focus+" · "+money(book.totals().get(focus)),result.getString("observation"),tips.getString(0),tips.getString(1));
                note(body,"AI suggestions can be wrong. Check the categories against your purchases.");
            }catch(JSONException invalid){cached=false;}
        }
        if(!cached&&!offline){
            LinearLayout intro=card(body,VIOLET,8);
            image(intro,R.drawable.ic_coach,36,PINE);
            txt(intro,"Your weekly review",22,INK,true,10);
            note(intro,"Get two saving ideas based on your "+book.items.size()+" logged purchases.");
        }
        if(!offline)button(body,"Use offline tips",MINT,PINE,()->{offline=true;error="";draw();});
        else if(cached)button(body,"Show saved Gemini review",MINT,PINE,()->{offline=false;draw();});
        note(body,"A live review sends this week’s labels, dates, amounts, categories and budget totals to Google. Leave out personal details.");
        breakdown();
        primary(!hasKey()?"Connect Gemini":!error.isEmpty()?"Retry with Gemini":cached?"Refresh with Gemini":"Review with Gemini",
            ()->{if(hasKey())review();else go(KEY);});
    }
    private void review(){
        if(busy||!fresh()||book.items.isEmpty())return;
        try{requestGemini(Coach.request(book,today,filipino()),false);}
        catch(JSONException invalid){error="Unable to prepare your review.";draw();}
    }
    private void requestGemini(JSONObject payload,boolean chat){
        final int id=++job;
        final Vault requestVault=vault;
        final Set<String> active=new HashSet<>(book.totals().keySet());
        busy=true;offline=false;error="";draw();
        new Thread(()->{
            try{
                String token=usesProjectKey()?BuildConfig.GEMINI_API_KEY:requestVault.read();
                JSONObject result=Coach.run(token,payload,active,chat);
                runOnUiThread(()->finishRequest(id,chat,result,""));
            }catch(Coach.Failure problem){runOnUiThread(()->finishRequest(id,chat,null,problem.getMessage()));}
            catch(Exception problem){runOnUiThread(()->finishRequest(id,chat,null,"Couldn’t read your Gemini key. Check Settings."));}
        },"GeminiCoach").start();
    }
    private void finishRequest(int id,boolean chat,JSONObject result,String failure){
        // Any ledger mutation invalidates this id before the replacement state is saved.
        if(id!=job||isFinishing()||isDestroyed()||!fresh())return;
        busy=false;error=failure;
        if(result!=null){
            if(chat){
                try{
                    week.addTurn(today,draft,Coach.answer(result,book,today,filipino()));
                    draft="";
                }catch(JSONException invalid){error="Please retry your question.";}
            }else{
                week.review=result.toString();week.reviewDay=today.toString();week.save();
            }
        }
        if(page==COACH)draw();
    }
    private void settings(){
        if(!demo){
            LinearLayout profile=card(body,MINT,6);
            txt(profile,"Signed in on this phone",14,GREEN,true,0);
            txt(profile,account.email,17,PINE,true,6);
            button(profile,"Log out",WHITE,PINE,this::logout);
            button(profile,"Explore demo",PINE,WHITE,()->mode(true));
        }
        section("This week");
        button(body,"Allowance  ·  "+money(book.budget),WHITE,PINE,()->go(BUDGET));
        section("Gemini");
        if(demo){
            note(body,"Live requests are disabled while you explore demo data.");
            button(body,"Reset demo expenses",WHITE,PINE,()->{data.clear();load();draw();});
        }else{
            if(usesProjectKey()){
                LinearLayout source=card(body,MINT,12);
                txt(source,"Using project .env",17,PINE,true,0);
                note(source,"Private debug build. Edit GEMINI_API_KEY and rebuild to change it. Do not share this APK.");
            }else{
                button(body,vault.present()?"Manage saved key":"Connect Gemini",WHITE,PINE,()->go(KEY));
            }
            Switch language=add(body,new Switch(this),F,W,0,10);language.setText("Filipino suggestions");
            language.setTextColor(INK);language.setTextSize(16);language.setMinHeight(dp(56));
            language.setChecked(prefs.getBoolean("filipino",false));
            language.setOnCheckedChangeListener((v,on)->{
                prefs.edit().putBoolean("filipino",on).apply();invalidateReview();
                week.review="";week.reviewDay="";week.save();toast("Applies to your next Gemini reply.");
            });
            note(body,"Use English or Filipino for Gemini chat and reviews.");
        }
        if(demo){
            section("Demo mode");
            note(body,"The sample week is saved separately. Offline suggestions use rules and never call Gemini.");
            button(body,"Exit demo",MINT,PINE,()->mode(false));
            button(body,"Log out",WHITE,PINE,this::logout);
        }
        section("Your data");
        note(body,"Records stay on this device. Chat and weekly reviews send your current week to Gemini. Chat also sends recent messages. Uninstalling clears local records.");
        if(!demo)button(body,"Erase personal records",PEACH,RED,()->new AlertDialog.Builder(this)
            .setTitle("Erase all personal weeks?").setMessage("This deletes your account’s expenses, allowances, chats and reviews. Your account, Gemini key and other users’ records stay on this phone.")
            .setNegativeButton("Cancel",null).setPositiveButton("Erase",(d,i)->{data.clear();load();draw();}).show());
        note(body,"BaonBuddy  ·  1.2   /   ITMSD 1");
    }
    private void key(){
        LinearLayout help=card(body,MINT,6);
        txt(help,vault.present()?"Key saved on this device":"Bring your own key",19,PINE,true,0);
        note(help,"Create a Gemini API key in Google AI Studio. Paste it here. Your key is encrypted with Android Keystore and won’t be shown again.");
        note(help,"Model  ·  "+Coach.MODEL);
        EditText input=field(vault.present()?"Replacement key":"API key","Paste key",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,300);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        note(body,"Use a dedicated key. Keep it out of screenshots, source files and submissions. Saving does not test a request.");
        if(vault.present())button(body,"Remove key",PEACH,RED,()->{invalidateReview();vault.remove();toast("Key removed");back();});
        primary("Save key",()->{
            String token=value(input);
            if(!token.matches("[!-~]{16,300}")){input.setError("Paste the complete key without spaces.");return;}
            try{vault.store(token);input.setText("");invalidateReview();toast("Key saved. Run a review to test it.");back();}
            catch(Exception failure){input.setError("Secure storage unavailable. Check your device lock.");}
        });
    }
}
