package ph.edu.itmsd.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** One database per installation. A Store always belongs to one account and one mode. */
final class BaonDatabase extends SQLiteOpenHelper {
    static final class Account {
        final long id;
        final String email;
        Account(long id,String email){this.id=id;this.email=email;}
        String namespace(String name){return id==1?name:name+"_"+id;}
    }

    private static BaonDatabase instance;
    static synchronized BaonDatabase get(Context context){
        if(instance==null)instance=new BaonDatabase(context.getApplicationContext());
        return instance;
    }
    private final Context context;
    private BaonDatabase(Context context){
        super(context,"baonbuddy.db",null,1);
        this.context=context;
    }

    @Override public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE accounts (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT NOT NULL UNIQUE, salt BLOB NOT NULL, rounds INTEGER NOT NULL, verifier BLOB NOT NULL)");
        db.execSQL("CREATE TABLE allowances (owner INTEGER NOT NULL REFERENCES accounts(id), demo INTEGER NOT NULL, cents INTEGER NOT NULL, PRIMARY KEY(owner,demo))");
        db.execSQL("CREATE TABLE weeks (owner INTEGER NOT NULL REFERENCES accounts(id), demo INTEGER NOT NULL, monday TEXT NOT NULL, document TEXT NOT NULL, PRIMARY KEY(owner,demo,monday))");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int from,int to){
        throw new IllegalStateException("Unsupported database version");
    }

    private SharedPreferences legacy(String file){
        return context.getSharedPreferences(file,Context.MODE_PRIVATE);
    }
    boolean hasLegacy(){
        return !legacy("options").getBoolean("accountsReady",false)
            && (!legacy("personal").getAll().isEmpty() || !legacy("example").getAll().isEmpty()
            || legacy("vault").contains("token"));
    }
    private void importWeeks(SQLiteDatabase db,long id,boolean demo){
        SharedPreferences old=legacy(demo?"example":"personal");
        Store store=new Store(db,id,demo);
        for(Map.Entry<String,?> entry:old.getAll().entrySet()){
            if(entry.getKey().matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))
                store.putWeek(entry.getKey(),(String)entry.getValue());
        }
        if(old.contains("allowance"))store.putAllowance(old.getLong("allowance",0));
    }

    // Called on the auth worker only. The account and legacy weeks commit together.
    Account register(String email,char[] password,boolean confirmed) throws GeneralSecurityException {
        if(!Passwords.valid(password))throw new IllegalArgumentException("Invalid password");
        byte[] salt=Passwords.salt();
        byte[] verifier=Passwords.derive(password,salt,Passwords.ROUNDS);
        SQLiteDatabase db=getWritableDatabase();
        Account account;
        db.beginTransaction();
        try{
            try(Cursor found=db.rawQuery("SELECT id FROM accounts WHERE email=?",new String[]{email})){
                if(found.moveToFirst())return null;
            }
            db.execSQL("INSERT INTO accounts(email,salt,rounds,verifier) VALUES(?,?,?,?)",
                new Object[]{email,salt,Passwords.ROUNDS,verifier});
            try(Cursor result=db.rawQuery("SELECT last_insert_rowid()",null)){
                result.moveToFirst();
                account=new Account(result.getLong(0),email);
            }
            if(account.id==1){
                if(hasLegacy()&&!confirmed)throw new IllegalStateException("Confirm import first");
                importWeeks(db,account.id,false);
                importWeeks(db,account.id,true);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        finishUpgrade(account);
        return account;
    }

    private void finishUpgrade(Account account){
        // A restart between the transaction and this cleanup cannot import the same weeks twice.
        if(account.id!=1||legacy("options").getBoolean("accountsReady",false))return;
        legacy("personal").edit().clear().commit();
        legacy("example").edit().clear().commit();
        legacy("options").edit().putBoolean("accountsReady",true).putBoolean("demo",false).commit();
    }

    Account login(String email,char[] password) throws GeneralSecurityException {
        SQLiteDatabase db=getReadableDatabase();
        Account account;
        try(Cursor row=db.rawQuery("SELECT id,salt,rounds,verifier FROM accounts WHERE email=?",new String[]{email})){
            if(!row.moveToFirst()){
                Passwords.derive(password,new byte[16],Passwords.ROUNDS);
                return null;
            }
            if(!Passwords.matches(password,row.getBlob(1),row.getInt(2),row.getBlob(3)))return null;
            account=new Account(row.getLong(0),email);
        }
        finishUpgrade(account);
        return account;
    }

    Store records(Account account,boolean demo){
        return new Store(getWritableDatabase(),account.id,demo);
    }
    static final class Store implements WeekStore.Storage {
        private final SQLiteDatabase db;
        private final String owner,mode;
        private Store(SQLiteDatabase db,long id,boolean demo){
            this.db=db;owner=Long.toString(id);mode=demo?"1":"0";
        }
        public String read(String monday){
            try(Cursor c=db.rawQuery("SELECT document FROM weeks WHERE owner=? AND demo=? AND monday=?",new String[]{owner,mode,monday})){
                return c.moveToFirst()?c.getString(0):null;
            }
        }
        public long allowance(){
            try(Cursor c=db.rawQuery("SELECT cents FROM allowances WHERE owner=? AND demo=?",new String[]{owner,mode})){
                return c.moveToFirst()?c.getLong(0):0;
            }
        }
        public List<String> keys(){
            List<String> dates=new ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT monday FROM weeks WHERE owner=? AND demo=?",new String[]{owner,mode})){
                while(c.moveToNext())dates.add(c.getString(0));
            }
            return dates;
        }
        private void putWeek(String monday,String document){
            db.execSQL("INSERT OR REPLACE INTO weeks(owner,demo,monday,document) VALUES(?,?,?,?)",new Object[]{owner,mode,monday,document});
        }
        private void putAllowance(long cents){
            db.execSQL("INSERT OR REPLACE INTO allowances(owner,demo,cents) VALUES(?,?,?)",new Object[]{owner,mode,cents});
        }
        public void write(String monday,String document,long cents){
            db.beginTransaction();
            try{
                putWeek(monday,document);
                putAllowance(cents);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        void clear(){
            db.beginTransaction();
            try{
                db.execSQL("DELETE FROM weeks WHERE owner=? AND demo=?",new Object[]{owner,mode});
                db.execSQL("DELETE FROM allowances WHERE owner=? AND demo=?",new Object[]{owner,mode});
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }
}
