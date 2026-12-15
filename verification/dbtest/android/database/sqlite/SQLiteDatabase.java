package android.database.sqlite;
import java.io.*;
import java.util.*;
import org.json.*;
import android.database.Cursor;
public class SQLiteDatabase {
    PrintWriter out;
    BufferedReader in;
    boolean ok;
    public SQLiteDatabase(){
        try{
            Process p=new ProcessBuilder("python","verification/dbtest/sql.py").redirectError(ProcessBuilder.Redirect.INHERIT).start();
            out=new PrintWriter(p.getOutputStream(),true);
            in=new BufferedReader(new InputStreamReader(p.getInputStream()));
        }catch(Exception e){throw new RuntimeException(e);}
    }
    Cursor exec(String sql,Object[] args){
        JSONArray values=new JSONArray();
        if(args!=null)for(Object arg:args)values.put(arg instanceof byte[]?new JSONObject().put("blob",Base64.getEncoder().encodeToString((byte[])arg)):arg);
        out.println(new JSONArray().put(sql).put(values));
        try{return new Cursor(new JSONArray(in.readLine()));}catch(Exception e){throw new RuntimeException(e);}
    }
    public void setForeignKeyConstraintsEnabled(boolean on){execSQL("PRAGMA foreign_keys = ON");}
    public void execSQL(String sql){exec(sql,null);}
    public void execSQL(String sql,Object[] args){exec(sql,args);}
    public Cursor rawQuery(String sql,String[] args){return exec(sql,args);}
    public void beginTransaction(){ok=false;execSQL("BEGIN");}
    public void setTransactionSuccessful(){ok=true;}
    public void endTransaction(){execSQL(ok?"COMMIT":"ROLLBACK");}
}
