package ph.edu.itmsd.mobile;

import java.time.LocalDate;
import java.util.*;
import org.json.*;
import static ph.edu.itmsd.mobile.Ledger.*;

/** Host-side tests. Uses an in-memory store for serialized weeks. */
public final class Checks {
    static int passed=0;
    static void check(boolean condition,String name){
        if(!condition)throw new AssertionError(name);
        System.out.println("PASS  "+name);passed++;
    }
    static WeekStore.Storage memory(){
        return new WeekStore.Storage(){
            final Map<String,String> weeks=new HashMap<>();
            long budget;
            public String read(String key){return weeks.get(key);}
            public long allowance(){return budget;}
            public Iterable<String> keys(){return weeks.keySet();}
            public void write(String key,String document,long cents){weeks.put(key,document);budget=cents;}
        };
    }
    static String reply(JSONObject data) throws Exception {
        JSONObject parts=new JSONObject().put("parts",new JSONArray().put(new JSONObject().put("text",data.toString())));
        JSONObject candidate=new JSONObject().put("finishReason","STOP").put("content",parts);
        return new JSONObject().put("candidates",new JSONArray().put(candidate)).toString();
    }
    static void reject(String raw,String title) throws Exception{
        try{Coach.parse(raw,new HashSet<>(Arrays.asList("Food","Transport")),false);throw new AssertionError(title);}
        catch(JSONException expected){check(true,title);}
    }
    public static void main(String[] args) throws Exception {
        check(Passwords.normalize("  BO@Example.com ").equals("bo@example.com"),"Email normalization");
        check(!Passwords.valid("short".toCharArray())&&!Passwords.valid("         ".toCharArray())
            && !Passwords.valid(new char[129]),"Reject short, blank and oversized passwords");
        char[] pass=" Sample pass! ".toCharArray();
        byte[] salt=Passwords.salt(),second=Passwords.salt();
        byte[] verifier=Passwords.derive(pass,salt,Passwords.ROUNDS);
        check(Passwords.valid(pass)&&Passwords.matches(pass,salt,Passwords.ROUNDS,verifier),"Correct password including spaces");
        check(!Passwords.matches("Sample pass!".toCharArray(),salt,Passwords.ROUNDS,verifier),"Wrong password rejected");
        check(!Arrays.equals(salt,second)&&!Passwords.matches(pass,second,Passwords.ROUNDS,verifier),"Unique account salts");
        check(amount("9.30")==930&&amount("0.01")==1&&amount("1,5")==150,"Centavo precision");
        check(money(100001).equals("₱1,000.01")&&money(120000).equals("₱1,200"),"Peso formatting");
        for(String bad:new String[]{"","0","-1","1.001","1,000","abc","1e4","1000000"}){
            try{amount(bad);throw new AssertionError(bad);}catch(IllegalArgumentException e){check(true,"Reject ["+bad+"]");}
        }
        LocalDate tue=LocalDate.of(2026,12,15);
        check(monday(tue.plusDays(5)).equals(tue.minusDays(1)),"Sunday belongs to same week");
        check(monday(LocalDate.of(2027,1,1)).equals(LocalDate.of(2026,12,28)),"New year boundary");
        check(guess("Jeepney fare").equals("Transport")&&guess("Pamasahe").equals("Transport"),"Local transport labels");
        check(guess("sprint").equals("Other"),"No partial-word matches");
        WeekStore.Storage prefs=memory();
        WeekStore w=new WeekStore(prefs,tue,false);
        Ledger l=w.ledger;l.budget=150000;
        l.items.add(new Entry("Coffee",4200,tue,"Food"));
        l.items.add(new Entry("Jeepney fare",2000,tue.minusDays(1),"Transport"));
        w.changed();
        check(l.spent()==6200&&l.daily(tue)==23966,"Daily guide rounds down");
        check(l.daily(tue.plusDays(5))==143800,"Sunday has one remaining day");
        check(l.totals().keySet().iterator().next().equals("Food"),"Largest category first");
        l.budget=100;check(l.daily(tue)==0,"Over budget never produces negative daily guide");l.budget=150000;
        WeekStore again=new WeekStore(prefs,tue,false);
        check(again.ledger.spent()==6200&&again.ledger.budget==150000,"Serialization round trip");
        WeekStore next=new WeekStore(prefs,tue.plusWeeks(1),false);
        check(next.ledger.spent()==0&&next.ledger.budget==150000&&next.weeks().size()==2,"Monday rolls forward allowance only");
        WeekStore demo=new WeekStore(memory(),tue,true);
        check(demo.ledger.spent()==42500&&demo.ledger.daily(tue)==17916,"Demo total and Tuesday pace");
        w.review="stale";w.changed();check(w.review.isEmpty(),"Edit clears stale review");
        JSONObject req=Coach.request(l,tue,true);
        check(req.getJSONObject("generationConfig").getString("responseMimeType").equals("application/json"),"Request uses JSON");
        check(req.toString().contains("Filipino")&&!req.toString().contains("api-key"),"Language and key separation");
        JSONObject schema=req.getJSONObject("generationConfig").getJSONObject("responseJsonSchema");
        check(schema.getJSONObject("properties").getJSONObject("focus").getJSONArray("enum").length()==2,"Review can focus only on active categories");
        JSONObject valid=new JSONObject().put("observation","Test only").put("focus","Transport")
             .put("actions",new JSONArray(Arrays.asList("One","Two")));
        String ok=reply(valid);
        check(Coach.parse(ok,l.totals().keySet(),false).getString("focus").equals("Transport"),"Complete fixture accepted");
        reject(ok.replace("STOP","MAX_TOKENS"),"Incomplete generation");
        reject(ok.replace("Transport","Invalid"),"Unknown category");
        reject("{}","No candidate");
        reject("garbage","Malformed response");
        reject(ok.replace("Two","One"),"Repeated action");
        reject(ok.replace("Test only","You have ₱9,999 left."),"Invented numeric balance");
        reject(ok.replace("Test only","x".repeat(141)),"Overlong AI sentence");
        check(guess("Pandesal").equals("Food") && guess("Pamasahe sa sikad").equals("Transport"),"Local food and fare");
        valid.remove("focus");
        reject(reply(valid),"Missing focus");
        w.addTurn(tue,"What about my coffee?","Check the Food category.");
        w.review="old food review";w.reviewDay=tue.toString();w.save();
        WeekStore restored=new WeekStore(prefs,tue,false);
        check(restored.chat.size()==2&&restored.review.equals(w.review),"Conversation and review survive a restart");
        JSONObject followUp=Coach.chatRequest(l,tue,true,restored.chat,"What about the next day?");
        JSONArray turns=followUp.getJSONArray("contents");
        check(turns.length()==3&&turns.getJSONObject(0).getString("role").equals("user")&&
            turns.getJSONObject(1).getString("role").equals("model")&&turns.getJSONObject(2).getString("role").equals("user"),
            "Follow-up uses alternating user and model turns");
        check(followUp.toString().contains("Filipino")&&followUp.toString().contains("coffee"),"Filipino preference and current history included");
        l.items.remove(0);
        w.changed();
        Ledger after=new WeekStore(prefs,tue,false).ledger;
        check(after.spent()==2000&&!after.totals().containsKey("Food"),"Delete Food, restart, keep just the fare");
        String afterDelete=Coach.request(after,tue,false).toString();
        check(!afterDelete.contains("Coffee")&&!afterDelete.contains("Food"),"Deleted category absent from entire new review request");
        WeekStore cleaned=new WeekStore(prefs,tue,false);
        check(cleaned.chat.isEmpty()&&cleaned.review.isEmpty(),"Delete invalidates saved review and chat across restart");
        JSONObject afterChat=Coach.chatRequest(after,tue,false,cleaned.chat,"What did I spend?");
        check(!afterChat.toString().toLowerCase(Locale.ROOT).contains("coffee")&&!afterChat.toString().contains("Food"),
            "Follow-up has no deleted data");
        Set<String> active=after.totals().keySet();
        String fixture=reply(new JSONObject().put("metric","balance").put("reply","Here is your balance."));
        JSONObject parsed=Coach.parse(fixture,active,true);
        check(Coach.answer(parsed,after,tue,false).contains(money(148000)),"Chat displays correct remaining pesos after deletion");
        String breakdown=Coach.answer(parsed.put("metric","breakdown"),after,tue,false);
        check(breakdown.contains("Transport")&&!breakdown.contains("Food"),"Breakdown lists only active categories");
        for(String bad:new String[]{"Reduce your food spending.","Magtipid sa pagkain.","You spent 999."}){
            try{Coach.parse(fixture.replace("Here is your balance.",bad),active,true);throw new AssertionError(bad);}
            catch(JSONException expected){check(true,"Chat rejects unsupported claim: "+bad);}
        }
        for(String bad:new String[]{ok.replace("Transport","Food"),ok.replace("Test only","Cook lunch at home."),ok.replace("One","Cut food costs.")}){
            try{Coach.parse(bad,active,false);throw new AssertionError(bad);}
            catch(JSONException expected){check(true,"Review rejects absent category or advice");}
        }
        for(int i=0;i<8;i++)cleaned.addTurn(tue,"Question "+i,"Answer "+i);
        check(cleaned.chat.size()==12&&cleaned.chat.get(0).equals("Question 2"),"Only six complete exchanges retained");
        check(new WeekStore(prefs,tue.plusDays(1),false).chat.isEmpty(),"New day starts fresh");
        cleaned.ledger.items.clear();cleaned.changed();
        try{Coach.request(cleaned.ledger,tue,false);throw new AssertionError("Empty ledger");}
        catch(JSONException expected){check(true,"Deleting last purchase disables review");}
        check(Coach.chatRequest(cleaned.ledger,tue,false,cleaned.chat,"Can I budget?").getJSONArray("contents").length()==1,
            "Chat available with no expenses and no old messages");
        check(Coach.error(429).contains("limit")&&Coach.error(403).contains("key")&&Coach.error(503).contains("503"),"Quota, key and server messages");
        System.out.println(passed+" host checks passed. Fixtures only. Device and live Gemini require separate tests.");
    }
}
