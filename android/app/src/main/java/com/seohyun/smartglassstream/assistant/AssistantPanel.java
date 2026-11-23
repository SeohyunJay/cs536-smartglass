package com.seohyun.smartglassstream.assistant;

import android.app.*;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

/** UI/controller only. Streaming, task rules, inference and persistence are separate. */
public final class AssistantPanel implements AutoCloseable {
    private final Activity activity;
    private final Supplier<FrameSnapshot> frames;
    private final TaskStateManager manager;
    private final AssistantStorage storage;
    private final ExecutorService inference=Executors.newSingleThreadExecutor();
    private final TextView instruction, feedback, state;
    private final ProgressBar progress;
    private final Spinner mode, mockResult;
    private final EditText proxyToken;
    private final CheckBox cloudConsent;
    private final Button start,check,previous,manual,pause,reset;
    private boolean busy,closed;
    private AiAnalyzer activeAnalyzer;
    private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    private final MonitoringPolicy monitor=new MonitoringPolicy();
    private final java.util.List<String> observations=new java.util.ArrayList<>();
    private final GlassesFeedbackClient glasses=new GlassesFeedbackClient();
    private final Supplier<String> glassesHost;
    private final CheckBox automatic,showGlasses;
    private final Spinner interval;
    private final EditText displayCode,question;
    private final TextView answer,displayStatus;
    private final Button retry,ask;
    private String lastDisplay="";
    private long taskStartedMs;
    private String lastEvaluationId,lastEvaluationStep;
    private boolean foreground=true;
    private final Runnable ticker=new Runnable(){ public void run(){
        if(closed)return;
        if(foreground&&automatic.isChecked()&&!busy&&manager.state()==TaskStateManager.State.ACTIVE
                &&monitor.ready(SystemClock.elapsedRealtime(),frames.get()))check(true);
        timer.postDelayed(this,1000);
    }};

    public AssistantPanel(Activity activity, LinearLayout parent, Supplier<FrameSnapshot> frames, Supplier<String> glassesHost) throws Exception {
        this.activity=activity; this.frames=frames;this.glassesHost=glassesHost;
        storage=new AssistantStorage(activity);
        manager=new TaskStateManager(AssistantStorage.loadTask(activity)); storage.restore(manager);
        ScrollView scroll=new ScrollView(activity);
        int height=(int)(activity.getResources().getDisplayMetrics().heightPixels*0.43);
        parent.addView(scroll,new LinearLayout.LayoutParams(-1,height));
        LinearLayout content=new LinearLayout(activity); content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        TextView title=new TextView(activity);title.setText(manager.task.name);title.setTextSize(20);content.addView(title);
        instruction=new TextView(activity);instruction.setTextSize(16);content.addView(instruction);
        progress=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(manager.task.steps.size());content.addView(progress);
        state=new TextView(activity);content.addView(state);
        feedback=new TextView(activity);feedback.setText("Start the task. Mock mode simulates results and does not inspect images.");content.addView(feedback);
        mode=spinner(content,new String[]{"Mock (no AI / no upload)","Real AI via laptop proxy"});
        mockResult=spinner(content,new String[]{"uncertain","completed","incomplete","possible_error","network error"});
        proxyToken=new EditText(activity);proxyToken.setSingleLine(true);
        proxyToken.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        proxyToken.setSaveEnabled(false);proxyToken.setHint("Local proxy token (not provider API key)");content.addView(proxyToken);
        cloudConsent=new CheckBox(activity);cloudConsent.setText("Allow selected frames and task questions to the provider selected on the laptop (OpenAI or Gemini). Google may use Gemini free-tier content to improve products. Applies to manual and enabled automatic checks.");content.addView(cloudConsent);
        automatic=new CheckBox(activity);automatic.setText("Automatic checks: two consistent observations per step");content.addView(automatic);
        interval=spinner(content,new String[]{"Every 10 seconds","Every 20 seconds","Every 30 seconds"});
        automatic.setOnCheckedChangeListener((b,on)->{monitor.reset(SystemClock.elapsedRealtime());storage.log("monitor_mode",manager,"automatic",on);});
        showGlasses=new CheckBox(activity);showGlasses.setText("Show instructions on glasses");content.addView(showGlasses);
        displayCode=new EditText(activity);displayCode.setHint("6-digit code shown on glasses");displayCode.setSingleLine(true);
        displayCode.setInputType(InputType.TYPE_CLASS_NUMBER);displayCode.setSaveEnabled(false);content.addView(displayCode);
        displayStatus=new TextView(activity);content.addView(displayStatus);
        showGlasses.setOnCheckedChangeListener((b,on)-> {lastDisplay="";if(!on)glasses.cancel();else render();});
        LinearLayout first=row(content),second=row(content);
        start=button(first,"Start Task",() -> { taskStartedMs=SystemClock.elapsedRealtime();manager.start();changed("start"); });
        check=button(first,"Check Step",()->check(false));
        manual=button(first,"Confirm Manually",() -> new AlertDialog.Builder(activity)
                .setMessage("Mark this step complete without AI verification?")
                .setPositiveButton("Confirm",(d,w)-> {
                    storage.log("manual_override",manager); manager.confirmManually(System.currentTimeMillis());cancel();
                    feedback.setText("Step confirmed manually; this was not AI verification.");changed("manual_complete");
                }).setNegativeButton("Cancel",null).show());
        previous=button(second,"Previous",() -> { cancel();manager.previous();feedback.setText("Returned to an earlier step. Later completion records were cleared.");changed("previous"); });
        pause=button(second,"Pause",() -> {
            if(manager.state()==TaskStateManager.State.PAUSED)manager.resume(); else { manager.pause();cancel(); }
            changed("pause_resume");
        });
        reset=button(second,"Reset",() -> new AlertDialog.Builder(activity).setMessage("Reset task progress?")
                .setPositiveButton("Reset",(d,w)-> { cancel();automatic.setChecked(false);manager.reset();observations.clear();feedback.setText("Task reset. Press Start Task.");changed("reset"); })
                .setNegativeButton("Cancel",null).show());
        LinearLayout third=row(content);
        retry=button(third,"Retry",()->check(false));
        button(third,"Export log",()-> {
            android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
            intent.setType("application/x-ndjson");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            intent.putExtra(android.content.Intent.EXTRA_TITLE,"assistant-"+storage.sessionId+".jsonl");
            activity.startActivityForResult(intent,71);
        });
        button(third,"Refresh glasses",()->{lastDisplay="";render();});
        question=new EditText(activity);question.setHint("Ask about this step (text only)");content.addView(question);
        ask=button(row(content),"Ask tutor",this::ask);
        answer=new TextView(activity);content.addView(answer);
        LinearLayout labels=row(content);
        button(labels,"Last check: done",()->label(true));
        button(labels,"Last check: not done",()->label(false));
        mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(android.widget.AdapterView<?> p) { }
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id) {
                cloudConsent.setChecked(false);
                automatic.setChecked(false);observations.clear();
                proxyToken.setVisibility(position==1?View.VISIBLE:View.GONE);
                cloudConsent.setVisibility(position==1?View.VISIBLE:View.GONE);
                mockResult.setVisibility(position==0?View.VISIBLE:View.GONE);
                render();
            }
        });
        storage.log("session_open",manager,"log_directory",storage.directory(),"app_version","part-b-v2",
                "device_model",android.os.Build.MODEL,"api",android.os.Build.VERSION.SDK_INT,
                "task_method","https://www.foldnfly.com/1.html","frame_freshness_limit_ms",3000,
                "auto_required_observations",2,"auto_cooldown_ms",5000);
        monitor.reset(SystemClock.elapsedRealtime());render();timer.postDelayed(ticker,1000);
    }
    private Spinner spinner(LinearLayout parent,String[] values) {
        Spinner spinner=new Spinner(activity);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(activity,android.R.layout.simple_spinner_item,values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);parent.addView(spinner);return spinner;
    }
    private LinearLayout row(LinearLayout parent) { LinearLayout row=new LinearLayout(activity);parent.addView(row);return row; }
    private Button button(LinearLayout row,String label,Runnable action) {
        Button b=new Button(activity);b.setText(label);b.setTextSize(11);
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->action.run());return b;
    }
    private void changed(String event) {monitor.stepChanged(SystemClock.elapsedRealtime());storage.log(event,manager);storage.save(manager);render();}
    private void label(boolean completed){
        if(lastEvaluationId==null){feedback.setText("Run a check before labeling its image.");return;}
        storage.log("human_label",manager,"request_id",lastEvaluationId,"checked_step_id",lastEvaluationStep,
                "ground_truth_completed",completed);
        android.widget.Toast.makeText(activity,"Recorded your label for the last checked image",android.widget.Toast.LENGTH_SHORT).show();
    }
    private void render() {
        TaskStateManager.State s=manager.state();
        instruction.setText(s==TaskStateManager.State.COMPLETED ? "All five stages are confirmed. Your paper airplane task is complete."
                : "Step "+(manager.index()+1)+" of "+manager.task.steps.size()+"\n"+manager.step().instruction);
        progress.setProgress(manager.completedCount());
        int simulated=0; for(String source:manager.completionSources())if("mock".equals(source))simulated++;
        state.setText("Status: "+s+" | "+manager.completedCount()+"/"+manager.task.steps.size()
                +(busy?" | request running":"")+(mode.getSelectedItemPosition()==0?" | MOCK":" | CLOUD")
                +(simulated==0?"":"\n"+simulated+" step(s) simulated. Reset before a real trial.")
                +(storage.error==null?"":"\n"+storage.error));
        start.setEnabled(s==TaskStateManager.State.NOT_STARTED);
        check.setEnabled(!busy&&(s==TaskStateManager.State.ACTIVE||s==TaskStateManager.State.ERROR));
        retry.setEnabled(check.isEnabled());ask.setEnabled(!busy&&s!=TaskStateManager.State.NOT_STARTED);
        manual.setEnabled(s==TaskStateManager.State.ACTIVE||s==TaskStateManager.State.CHECKING||s==TaskStateManager.State.ERROR);
        previous.setEnabled(s!=TaskStateManager.State.NOT_STARTED);
        pause.setEnabled(s!=TaskStateManager.State.NOT_STARTED&&s!=TaskStateManager.State.COMPLETED);
        pause.setText(s==TaskStateManager.State.PAUSED?"Resume":"Pause");
        mode.setEnabled(!busy);mockResult.setEnabled(!busy);proxyToken.setEnabled(!busy);cloudConsent.setEnabled(!busy);
        automatic.setEnabled(!busy);interval.setEnabled(!busy);
        if(s==TaskStateManager.State.COMPLETED)automatic.setChecked(false);
        if(showGlasses.isChecked()&&foreground) {
            String text=(mode.getSelectedItemPosition()==0?"MOCK | ":"")+s+"\n"+instruction.getText()+"\n"+feedback.getText();
            if(text.length()>450)text=text.substring(0,450);
            String host=glassesHost.get(),code=displayCode.getText().toString().trim();
            if(!text.equals(lastDisplay)&&!host.isEmpty()&&code.matches("[0-9]{6}")) {
                lastDisplay=text;long queued=SystemClock.elapsedRealtime();
                glasses.send(host,code,text,outcome->activity.runOnUiThread(()-> {if(!closed){
                    displayStatus.setText("Glasses: "+outcome);
                    storage.log("glasses_delivery",manager,"outcome",outcome,"queued_elapsed_ms",queued,
                            "ack_elapsed_ms",SystemClock.elapsedRealtime());
                    if(!outcome.equals("sent"))lastDisplay="";
                }}));
            }
        }
    }
    private void check(boolean auto) {
        long pressed=SystemClock.elapsedRealtime();
        storage.log("check_pressed",manager,"check_elapsed_ms",pressed);
        if(busy)return;
        boolean real=mode.getSelectedItemPosition()==1;
        FrameSnapshot frame=frames.get();
        if(real && (frame==null||!frame.fresh(pressed))) {
            feedback.setText("No recent frame. Connect the glasses stream and try again.");
            storage.log("check_rejected",manager,"reason","missing_or_stale_frame");return;
        }
        if(real && (!cloudConsent.isChecked() || proxyToken.getText().toString().trim().length()<24)) {
            feedback.setText("Enter the local proxy token and enable selected-frame upload first.");return;
        }
        if(auto&&!monitor.reserve(frame,pressed,(interval.getSelectedItemPosition()+1)*10000L))return;
        TaskStateManager.Ticket ticket=manager.beginCheck();if(ticket==null)return;
        String selected=mockResult.getSelectedItem().toString();
        AiAnalyzer analyzer=real?new ProxyAiAnalyzer(proxyToken.getText().toString(),observations):
                new MockAiAnalyzer("network error".equals(selected)?AnalysisResult.Status.uncertain:AnalysisResult.Status.valueOf(selected),"network error".equals(selected));
        activeAnalyzer=analyzer;busy=true;
        feedback.setText(real?"Checking the selected frame. Live preview continues...":"MOCK check: no visual analysis.");
        storage.log("check_accepted",manager,"request_id",ticket.requestId,"check_elapsed_ms",pressed,
                "frame_id",frame==null?null:frame.id,"frame_received_elapsed_ms",frame==null?null:frame.receivedElapsedMs,
                "frame_capture_timestamp",null,"mode",real?"cloud":"mock","automatic",auto,
                "interval_ms",(interval.getSelectedItemPosition()+1)*10000);
        render();
        inference.execute(() -> {
            long began=SystemClock.elapsedRealtime();
            activity.runOnUiThread(() -> { if(!closed)storage.log("ai_request_start",manager,
                    "request_id",ticket.requestId,"checked_step_id",manager.task.steps.get(ticket.stepIndex).id,"request_start_elapsed_ms",began); });
            AnalysisResult result=null;String failure=null;
            try { result=analyzer.analyze(manager.task,ticket,frame); }
            catch(Exception ex) { failure=ex.getClass().getSimpleName()+": Check the proxy, connection and response format."; }
            long ended=SystemClock.elapsedRealtime();AnalysisResult finalResult=result;String finalFailure=failure;
            activity.runOnUiThread(() -> {
                if(closed)return;
                busy=false;activeAnalyzer=null;
                boolean accepted=manager.accepts(ticket);int before=manager.completedCount();
                boolean allowAdvance=true;
                if(accepted&&auto&&finalFailure==null)allowAdvance=monitor.observe(finalResult);
                if(accepted&&!auto)monitor.failed();
                if(finalFailure==null)manager.apply(ticket,finalResult,System.currentTimeMillis(),real?"ai":"mock",allowAdvance);
                else {manager.fail(ticket);monitor.failed();if(auto)automatic.setChecked(false);}
                boolean advanced=manager.completedCount()>before;
                if(advanced)monitor.stepChanged(SystemClock.elapsedRealtime());
                storage.log("ai_response",manager,"request_id",ticket.requestId,"checked_step_id",manager.task.steps.get(ticket.stepIndex).id,
                        "check_elapsed_ms",pressed,"request_start_elapsed_ms",began,"response_end_elapsed_ms",ended,
                        "ai_request_latency_ms",ended-began,"result",finalResult==null?null:finalResult.status.name(),
                        "accepted",accepted,"advanced",advanced,"error",finalFailure,"mode",real?"cloud":"mock","automatic",auto);
                if(accepted) {
                    feedback.setText(finalFailure==null ? (real?"":"MOCK — ")+finalResult.status+"\nObserved: "+finalResult.observedState
                            +"\n"+finalResult.feedback+"\n"+finalResult.suggestedAction
                            : "Check failed; your step is unchanged. "+finalFailure);
                    if(finalFailure==null) {
                        lastEvaluationId=ticket.requestId;lastEvaluationStep=manager.task.steps.get(ticket.stepIndex).id;
                        observations.add("Step "+(ticket.stepIndex+1)+": "+finalResult.status+"; "+finalResult.observedState);
                        while(observations.size()>3)observations.remove(0);
                        if(auto&&!allowAdvance&&finalResult.status==AnalysisResult.Status.completed)
                            feedback.append("\nFirst positive observation; waiting for another distinct frame.");
                    }
                    if(analyzer instanceof ProxyAiAnalyzer){ProxyAiAnalyzer proxy=(ProxyAiAnalyzer)analyzer;
                        storage.log("ai_transport",manager,"request_id",ticket.requestId,"request_json_bytes",proxy.requestBytes,
                                "response_json_bytes",proxy.responseBytes,"response_received_elapsed_ms",proxy.responseReceivedMs,
                                "validated_elapsed_ms",proxy.validatedMs,"model",proxy.model);
                    }
                    if(advanced)storage.log("step_recognized",manager,"checked_step_id",manager.task.steps.get(ticket.stepIndex).id,
                            "request_id",ticket.requestId,"source",real?"ai":"mock");
                    storage.save(manager);
                }
                render();
                if(accepted)storage.log("instruction_displayed",manager,"request_id",ticket.requestId,
                        "selected_frame_to_instruction_ms",frame==null?null:SystemClock.elapsedRealtime()-frame.receivedElapsedMs,
                        "check_to_instruction_ms",SystemClock.elapsedRealtime()-pressed);
                if(advanced&&manager.state()==TaskStateManager.State.COMPLETED)storage.log("task_completed",manager,
                        "session_task_duration_ms",taskStartedMs==0?null:SystemClock.elapsedRealtime()-taskStartedMs);
            });
        });
    }
    private void cancel() { if(activeAnalyzer!=null)activeAnalyzer.cancel(); }
    private void ask() {
        if(busy)return;
        String text=question.getText().toString().trim();if(text.isEmpty()||text.length()>500){answer.setText("Enter a question of 1-500 characters.");return;}
        if(mode.getSelectedItemPosition()==0){answer.setText("MOCK tutor (no AI): "+manager.step().instruction+"\nLook for: "+manager.step().evidence);return;}
        if(!cloudConsent.isChecked()||proxyToken.getText().toString().trim().length()<24){answer.setText("Enable cloud consent and enter the local proxy token.");return;}
        long revision=manager.revision();int step=manager.index();long began=SystemClock.elapsedRealtime();
        ProxyAiAnalyzer analyzer=new ProxyAiAnalyzer(proxyToken.getText().toString(),observations);
        activeAnalyzer=analyzer;busy=true;answer.setText("Asking tutor (text only)...");render();
        storage.log("question_start",manager);
        inference.execute(()->{
            String response;
            try {response=analyzer.ask(manager.task,step,text);}catch(Exception error){response="Tutor unavailable: "+error.getClass().getSimpleName();}
            String finalAnswer=response;
            activity.runOnUiThread(()->{if(closed)return;busy=false;activeAnalyzer=null;
                boolean accepted=manager.revision()==revision;
                if(accepted)answer.setText(finalAnswer);
                storage.log("question_end",manager,"accepted",accepted,"duration_ms",SystemClock.elapsedRealtime()-began);
                render();
            });
        });
    }
    public void streamEvent(String name,Object... values){if(!closed)storage.log(name,manager,values);}
    public void export(android.net.Uri uri){storage.export(activity,uri,outcome->activity.runOnUiThread(()->{if(!closed)feedback.setText(outcome);}));}
    public void onResume(){foreground=true;}
    public void onPause() {
        foreground=false;automatic.setChecked(false);glasses.cancel();lastDisplay="";
        manager.pause();cancel();storage.log("activity_pause",manager,"request_invalidated",busy);storage.save(manager);render();
    }
    @Override public void close() {
        closed=true;timer.removeCallbacks(ticker);glasses.close();manager.pause();cancel();inference.shutdownNow();storage.close();
    }
}
