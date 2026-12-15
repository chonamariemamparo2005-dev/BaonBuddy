package android.database;
import org.json.*;
import java.util.Base64;
public class Cursor implements AutoCloseable{
    JSONArray rows;int i=-1;
    public Cursor(JSONArray rows){this.rows=rows;}
    public boolean moveToFirst(){i=0;return rows.length()>0;}
    public boolean moveToNext(){return ++i<rows.length();}
    public byte[] getBlob(int k){return Base64.getDecoder().decode(getString(k));}
    public long getLong(int k){return rows.getJSONArray(i).getLong(k);}
    public int getInt(int k){return (int)getLong(k);}
    public String getString(int k){return rows.getJSONArray(i).getString(k);}
    public void close(){}
}
