package ph.edu.itmsd.mobile;
import android.content.*;
import java.time.LocalDate;
import static ph.edu.itmsd.mobile.Checks.check;
public class DbTest {
    public static void main(String[] args)throws Exception{
        Context context=new Context();
        SharedPreferences old=context.getSharedPreferences("personal",0);
        old.put("allowance",9900L);
        old.put("2026-12-14","{\"budget\":9900,\"entries\":[{\"name\":\"Rice\",\"date\":\"2026-12-15\",\"cost\":2600,\"category\":\"Food\"}],\"format\":2}");
        LocalDate today=LocalDate.of(2026,12,15);
        String first="one@example.com",second="two@example.com";
        char[] pass="two test accounts".toCharArray();
        BaonDatabase db=BaonDatabase.get(context);
        try{db.register(first,pass,false);throw new AssertionError();}catch(IllegalStateException expected){}
        check(db.hasLegacy()&&db.login(first,pass)==null,"Unconfirmed import rolls back both account and data");
        BaonDatabase.Account a=db.register(first,pass,true);
        check(a.id==1&&!db.hasLegacy()&&old.getAll().isEmpty(),"Import committed once");
        BaonDatabase.Store personal=db.records(a,false);
        WeekStore w=new WeekStore(personal,today,false);
        check(w.ledger.spent()==2600&&w.ledger.budget==9900&&personal.allowance()==9900,"Old purchase and allowance migrated");
        check(db.register(first,pass,false)==null,"Duplicate signup rejected");
        check(db.login(first,"Wrong test".toCharArray())==null,"Incorrect login rejected");
        check(db.login(first,pass).id==a.id,"Correct login accepted");
        w.addTurn(today,"Do I have enough?","Check your budget.");
        BaonDatabase.Account b=db.register(second,pass,false);
        check(!a.namespace("vault").equals(b.namespace("vault"))&&!a.namespace("options").equals(b.namespace("options")),"Independent settings and device key namespaces");
        BaonDatabase.Store other=db.records(b,false);
        WeekStore otherWeek=new WeekStore(other,today,false);
        check(otherWeek.chat.isEmpty()&&otherWeek.ledger.budget==0&&otherWeek.ledger.items.isEmpty(),"Second account starts empty");
        otherWeek.ledger.budget=20000;otherWeek.save();
        WeekStore demo=new WeekStore(db.records(a,true),today,true);
        check(demo.ledger.spent()==42500&&personal.allowance()==9900&&other.allowance()==20000,"Two users and demo share a week without collisions");
        db.records(a,true).clear();
        check(new WeekStore(db.records(db.login(first,pass),false),today,false).chat.size()==2,"Chat retained on login after demo reset");
        WeekStore next=new WeekStore(personal,today.plusWeeks(1),false);next.save();
        check(next.weeks().size()==2&&next.ledger.budget==9900&&other.keys().size()==1,"Week history and rollover isolated");
        personal.clear();
        check(personal.keys().isEmpty()&&personal.allowance()==0&&other.allowance()==20000&&other.keys().size()==1,"Clearing one user preserves the other");
        System.out.println(Checks.passed+" SQLite checks passed using host adapters.");
    }
}
