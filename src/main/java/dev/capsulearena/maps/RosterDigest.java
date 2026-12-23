package dev.capsulearena.maps;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.Function;

/** Order-independent identity of the effective registry, independent of connection order. */
record RosterDigest(int count,String hash){
    private static void field(MessageDigest digest,String text){
        digest.update(text.getBytes(StandardCharsets.UTF_8));digest.update((byte)0);
    }
    static RosterDigest compute(Collection<String> entries,String manifest,Function<String,String> binding,Map<String,byte[]> docs){
        var ids=new TreeSet<>(entries);
        try{
            var digest=MessageDigest.getInstance("SHA-256");
            var document=MessageDigest.getInstance("SHA-256");
            field(digest,"roster-v1");field(digest,manifest);
            for(var key:ids){
                field(digest,key);field(digest,binding.apply(key));
                byte[] bytes=docs.get(key);
                digest.update((byte)(bytes==null?0:1));
                if(bytes!=null)digest.update(document.digest(bytes));
            }
            return new RosterDigest(ids.size(),HexFormat.of().formatHex(digest.digest()));
        }catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    boolean accepts(int n,String digest){return count>0&&count==n&&hash.equals(digest);}
}
