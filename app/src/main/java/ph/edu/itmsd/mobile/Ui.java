package ph.edu.itmsd.mobile;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.text.InputFilter;
import android.util.TypedValue;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

abstract class Ui extends Activity {
    static final int PINE=0xff103f37, GREEN=0xff11604d, LIME=0xffd8fa76,
        WHITE=Color.WHITE, INK=0xff162f2b, MUTED=0xff536963, LINE=0xffdfe6de,
        MINT=0xffe0f3e9, PEACH=0xffffe2cd, VIOLET=0xffebe6ff, RED=0xff982d26;
    static final int[] COLORS={PEACH,0xffd8ecff,VIOLET,0xfffff0bc,0xfffbe0ec,MINT};
    static final int[] ICONS={R.drawable.ic_food,R.drawable.ic_transport,R.drawable.ic_school,
        R.drawable.ic_load,R.drawable.ic_leisure,R.drawable.ic_other};
    static final int F=-1,W=-2;
    LinearLayout root,header,body,actions,tabs,coachTabs;
    ScrollView scroll;

    void init(){
        setContentView(R.layout.activity_main);
        root=findViewById(R.id.root);
        header=findViewById(R.id.header);
        body=findViewById(R.id.content);
        tabs=findViewById(R.id.tabs);
        coachTabs=findViewById(R.id.coachTabs);
        actions=findViewById(R.id.actions);
        scroll=findViewById(R.id.scroll);
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view,insets)->{
                android.graphics.Insets s=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                view.setPadding(s.left,s.top,s.right,s.bottom);
                return insets;
            });
            root.requestApplyInsets();
        } else root.setFitsSystemWindows(true);
        int gutter=Math.max(0,(getResources().getConfiguration().screenWidthDp-560)/2);
        if(gutter>0) for(View v:new View[]{header,scroll,actions,tabs,coachTabs})v.getLayoutParams().width=dp(560);
    }
    int dp(int n){return n<0?n:Math.round(n*getResources().getDisplayMetrics().density);}
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    <T extends View> T add(LinearLayout p,T v,int width,int height,float weight,int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(width),dp(height),weight);
        lp.topMargin=dp(top);p.addView(v,lp);return v;
    }
    LinearLayout box(LinearLayout p,boolean horizontal,int top){
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        v.setGravity(horizontal?Gravity.CENTER_VERTICAL:Gravity.START);
        return add(p,v,F,W,0,top);
    }
    void space(LinearLayout p,int size){add(p,new Space(this),size,size,0,0);}
    void grow(View v){
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();
        lp.width=0;lp.weight=1;
    }
    GradientDrawable bg(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    void tap(View v,Runnable action){
        v.setMinimumHeight(dp(48));v.setMinimumWidth(dp(48));v.setFocusable(true);
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x290c6c54),null,bg(WHITE,16)));
        v.setOnClickListener(ignored->action.run());
    }
    LinearLayout card(LinearLayout p,int color,int top){
        LinearLayout v=box(p,false,top);v.setBackground(bg(color,23));pad(v,17,16);return v;
    }
    TextView txt(LinearLayout p,String s,int size,int color,boolean bold,int top){
        TextView t=new TextView(this);
        t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(2),1f);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        if(bold&&size>=20)t.setTypeface(Typeface.DEFAULT_BOLD);
        return add(p,t,p.getOrientation()==LinearLayout.HORIZONTAL?W:F,W,0,top);
    }
    void note(LinearLayout p,String s){txt(p,s,14,MUTED,false,6);}
    void section(String s){txt(body,s,19,INK,true,20);}
    ImageView image(LinearLayout p,int res,int size,int color){
        ImageView i=new ImageView(this);i.setImageResource(res);
        if(color!=0)i.setColorFilter(color);
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return add(p,i,size,size,0,0);
    }
    void badge(LinearLayout p,int icon,int color){
        ImageView v=image(p,icon,42,PINE);pad(v,10,10);v.setBackground(bg(color,15));space(p,12);
    }
    void iconButton(LinearLayout p,int icon,String description,Runnable fn){
        ImageView i=image(p,icon,48,PINE);pad(i,12,12);i.setContentDescription(description);
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);tap(i,fn);
    }
    TextView button(LinearLayout p,String s,int color,int fg,Runnable action){
        TextView t=txt(p,s,16,fg,true,8);t.setGravity(Gravity.CENTER);pad(t,12,15);
        t.setBackground(bg(color,18));tap(t,action);t.setMinHeight(dp(54));
        t.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName(Button.class.getName());
            }});
        return t;
    }
    void primary(String s,Runnable action){button(actions,s,PINE,WHITE,action);}
    void divider(LinearLayout p){View d=add(p,new View(this),F,1,0,0);d.setBackgroundColor(LINE);}
    EditText field(String label,String hint,int input,int max){
        TextView title=txt(body,label,15,INK,true,18);
        EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(input);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        e.setTextSize(18);e.setTextColor(INK);e.setHint(hint);e.setHintTextColor(MUTED);
        e.setId(View.generateViewId());title.setLabelFor(e.getId());e.setSaveEnabled(false);
        GradientDrawable b=bg(WHITE,16);b.setStroke(dp(1),0xff83948d);e.setBackground(b);
        e.setOnFocusChangeListener((v,f)->b.setStroke(dp(f?2:1),f?GREEN:0xff83948d));
        e.setMinHeight(dp(58));pad(e,15,14);
        return add(body,e,F,W,0,8);
    }
    void meter(LinearLayout p,long part,long total,int color,int track,int height){
        FrameLayout bar=add(p,new FrameLayout(this),F,height,0,10);
        bar.setBackground(bg(track,10));
        View fill=new View(this);fill.setBackground(bg(color,10));
        bar.addView(fill,new FrameLayout.LayoutParams(0,F));
        bar.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int w=total<=0?0:(int)Math.round((r-l)*Math.min(1,part/(double)total));
            if(fill.getLayoutParams().width!=w){
                FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(w,F);
                fill.setLayoutParams(lp);
            }
        });
    }
    void reset(){
        coachTabs.removeAllViews();
        coachTabs.setVisibility(View.GONE);
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        for(LinearLayout p:new LinearLayout[]{header,body,actions,tabs})p.removeAllViews();
        pad(header,16,10);pad(actions,20,10);pad(tabs,8,6);
        actions.setVisibility(View.VISIBLE);tabs.setVisibility(View.VISIBLE);scroll.scrollTo(0,0);
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
