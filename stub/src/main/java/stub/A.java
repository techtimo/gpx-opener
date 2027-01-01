package stub;
public class A extends android.app.Activity { protected void onCreate(android.os.Bundle b){super.onCreate(b);android.widget.TextView t=new android.widget.TextView(this);t.setText("\n\n\n\nSTUB "+getPackageName()+" "+getIntent().getType());setContentView(t);} }
