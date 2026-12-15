package ph.edu.itmsd.mobile;

import java.time.LocalDate;
import java.util.*;
import org.json.*;

/** One document per Monday within the active account and mode. */
final class WeekStore {
    interface Storage {
        String read(String monday);
        long allowance();
        Iterable<String> keys();
        void write(String monday,String document,long cents);
    }
    private final Storage storage;
    final LocalDate start;
    final Ledger ledger=new Ledger();
    String review="",reviewDay="";
    final List<String> chat=new ArrayList<>();
    private String chatDay="";
    WeekStore(Storage storage,LocalDate day,boolean demo){
        this(storage,day,demo,false);
    }
    WeekStore(Storage storage,LocalDate day,boolean demo,boolean archived){
        this.storage=storage;
        start=Ledger.monday(day);
        String raw=storage.read(start.toString());
        if(raw==null){
            ledger.budget=storage.allowance();
            if(demo){
                ledger.budget=150000;
                sample("Chicken rice",8500,day);
                sample("Jeepney fare",2000,day);
                sample("Print project",4500,day);
                sample("Mobile load",10000,start);
                sample("School supplies",17500,start);
                save();
            }
            return;
        }
        try{
            JSONObject obj=new JSONObject(raw);
            ledger.budget=obj.getLong("budget");
            // v1 reviews could overwrite categories. Drop those generated results on upgrade.
            boolean current=obj.optInt("format")==2;
            if(current&&day.toString().equals(obj.optString("day"))){
                review=obj.optString("review","");
                reviewDay=day.toString();
            }
            if(current&&day.toString().equals(obj.optString("chatDay"))){
                JSONArray messages=obj.optJSONArray("chat");
                if(messages!=null && messages.length()%2==0 && messages.length()<=12){
                    chatDay=day.toString();
                    for(int i=0;i<messages.length();i++)chat.add(messages.getString(i));
                }
            }
            JSONArray es=obj.getJSONArray("entries");
            for(int i=0;i<es.length();i++){
                JSONObject e=es.getJSONObject(i);
                String name=e.getString("name"),category=e.getString("category");
                if(!current&&!archived)category=Ledger.guess(name);
                ledger.items.add(new Ledger.Entry(name,e.getLong("cost"),
                    LocalDate.parse(e.getString("date")),category));
            }
        } catch(JSONException e){throw new IllegalStateException("Invalid saved week",e);}
    }
    private void sample(String label,long cents,LocalDate day){
        ledger.items.add(new Ledger.Entry(label,cents,day,Ledger.guess(label)));
    }
    List<LocalDate> weeks(){
        List<LocalDate> dates=new ArrayList<>();
        dates.add(start);
        for(String key:storage.keys())if(key.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")&&!key.equals(start.toString()))
            dates.add(LocalDate.parse(key));
        dates.sort(Collections.reverseOrder());
        return dates;
    }
    void addTurn(LocalDate day,String question,String answer){
        if(!day.toString().equals(chatDay))chat.clear();
        chatDay=day.toString();
        chat.add(question);chat.add(answer);
        while(chat.size()>12)chat.subList(0,2).clear();
        save();
    }
    void clearChat(){
        chat.clear();chatDay="";
    }
    void changed(){
        review=""; reviewDay="";
        clearChat();
        ledger.items.sort((a,b)->b.date.compareTo(a.date));
        save();
    }
    void save(){
        try{
            JSONArray es=new JSONArray();
            for(Ledger.Entry e:ledger.items)
                es.put(new JSONObject().put("name",e.label).put("cost",e.cost)
                    .put("date",e.date.toString()).put("category",e.category));
            JSONObject obj=new JSONObject().put("format",2).put("budget",ledger.budget).put("entries",es)
                .put("chat",new JSONArray(chat)).put("chatDay",chatDay)
                .put("review",review).put("day",reviewDay);
            storage.write(start.toString(),obj.toString(),ledger.budget);
        } catch(JSONException impossible){throw new IllegalStateException(impossible);}
    }
}
