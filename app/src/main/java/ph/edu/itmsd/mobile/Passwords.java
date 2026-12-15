package ph.edu.itmsd.mobile;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class Passwords {
    static final int ROUNDS=600000;

    static String normalize(String email){
        return email.trim().toLowerCase(Locale.ROOT);
    }
    static boolean valid(char[] password){
        if(password.length<8 || password.length>128)return false;
        for(char c:password)if(!Character.isWhitespace(c))return true;
        return false;
    }
    static byte[] salt(){
        byte[] bytes=new byte[16];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }
    static byte[] derive(char[] password,byte[] salt,int rounds) throws GeneralSecurityException {
        PBEKeySpec spec=new PBEKeySpec(password,salt,rounds,256);
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        finally{spec.clearPassword();}
    }
    static boolean matches(char[] password,byte[] salt,int rounds,byte[] expected) throws GeneralSecurityException {
        return MessageDigest.isEqual(expected,derive(password,salt,rounds));
    }
}
