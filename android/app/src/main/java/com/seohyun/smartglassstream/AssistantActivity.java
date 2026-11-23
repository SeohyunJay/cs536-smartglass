package com.seohyun.smartglassstream;

import android.widget.LinearLayout;
import android.widget.TextView;
import com.seohyun.smartglassstream.assistant.AssistantPanel;

/** Reuses the Part A receiver, including its preview and connection controls. */
public final class AssistantActivity extends ReceiverActivity {
    private AssistantPanel assistant;
    @Override protected void addAssistantControls(LinearLayout root) {
        try { assistant=new AssistantPanel(this,root,this::latestFrame,this::glassesHost); }
        catch(Exception error) {
            TextView message=new TextView(this);
            message.setText("Cannot load assistant: "+error.getMessage());root.addView(message);
        }
    }
    @Override protected void onResume(){super.onResume();if(assistant!=null)assistant.onResume();}
    @Override protected void streamEvent(String name,Object... values){if(assistant!=null)assistant.streamEvent(name,values);}
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request==71&&result==RESULT_OK&&data!=null&&data.getData()!=null&&assistant!=null)assistant.export(data.getData());
    }
    @Override protected void onPause() { if(assistant!=null)assistant.onPause();super.onPause(); }
    @Override protected void onDestroy() { if(assistant!=null)assistant.close();super.onDestroy(); }
}
