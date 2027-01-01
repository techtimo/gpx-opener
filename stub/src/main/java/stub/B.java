package stub;
public class B extends android.app.Activity { protected void onCreate(android.os.Bundle b){super.onCreate(b); startActivity(new android.content.Intent(getIntent()).setClass(this,A.class).setFlags(0)); finish();} }
