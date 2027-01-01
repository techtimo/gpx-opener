package stub;
import android.content.*; import android.database.Cursor; import android.net.Uri; import android.os.*; import java.io.*;
public class P extends ContentProvider {
 public boolean onCreate(){return true;} public Cursor query(Uri u,String[] a,String b,String[] c,String d){return null;} public String getType(Uri u){return "application/octet-stream";}
 public Uri insert(Uri u,ContentValues v){return null;} public int delete(Uri u,String s,String[] a){return 0;} public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
 public ParcelFileDescriptor openFile(Uri u,String m) throws FileNotFoundException { try { File f=new File(getContext().getCacheDir(),"x"); FileWriter w=new FileWriter(f); w.write("<gpx version=\"1.1\"></gpx>"); w.close(); return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);} catch(IOException e){throw new FileNotFoundException(""+e);} }
}
