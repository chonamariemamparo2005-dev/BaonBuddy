package android.content;
import java.util.*;
public class SharedPreferences{
    Map<String,Object> data=new HashMap<>();
    public Map<String,?> getAll(){return data;}
    public boolean contains(String key){return data.containsKey(key);}
    public long getLong(String key,long def){return (long)data.getOrDefault(key,def);}
    public boolean getBoolean(String key,boolean def){return (boolean)data.getOrDefault(key,def);}
    public SharedPreferences edit(){return this;}
    public SharedPreferences clear(){data.clear();return this;}
    public SharedPreferences putBoolean(String key,boolean val){data.put(key,val);return this;}
    public void put(String key,Object val){data.put(key,val);}
    public boolean commit(){return true;}
}
