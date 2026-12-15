package android.database.sqlite;
import android.content.Context;
public abstract class SQLiteOpenHelper {
    SQLiteDatabase db;
    public SQLiteOpenHelper(Context c,String name,Object factory,int version){}
    public SQLiteDatabase getWritableDatabase(){
        if(db==null){db=new SQLiteDatabase();onConfigure(db);onCreate(db);}
        return db;
    }
    public SQLiteDatabase getReadableDatabase(){return getWritableDatabase();}
    public abstract void onConfigure(SQLiteDatabase db);
    public abstract void onCreate(SQLiteDatabase db);
    public abstract void onUpgrade(SQLiteDatabase db,int from,int to);
}
