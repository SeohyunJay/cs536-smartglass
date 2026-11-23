package com.seohyun.smartglassstream.assistant;
import org.junit.Test;
import static org.junit.Assert.*;
public class MonitoringPolicyTest {
    private FrameSnapshot frame(int content,long time){return new FrameSnapshot(new byte[]{(byte)content},content,0,time);}
    private AnalysisResult result(AnalysisResult.Status status){return new AnalysisResult(status,"Observed","Feedback","Action");}
    @Test public void requiresTwoConsistentResults(){
        MonitoringPolicy p=new MonitoringPolicy();p.reset(0);
        assertFalse(p.observe(result(AnalysisResult.Status.completed)));
        assertTrue(p.observe(result(AnalysisResult.Status.completed)));
        p.observe(result(AnalysisResult.Status.uncertain));assertEquals(0,p.confirmations());
        assertFalse(p.observe(result(AnalysisResult.Status.completed)));p.failed();assertEquals(0,p.confirmations());
    }
    @Test public void intervalStaleAndDuplicateGuards(){
        MonitoringPolicy p=new MonitoringPolicy();p.reset(0);
        assertTrue(p.reserve(frame(1,10),10,10000));
        assertFalse(p.reserve(frame(2,100),100,10000));
        assertFalse(p.reserve(frame(2,100),10010,10000));
        assertFalse(p.reserve(frame(1,10010),10010,10000));
        assertTrue(p.reserve(frame(2,10010),10010,10000));
    }
    @Test public void nextStepCannotReuseImageOrPredateInstruction(){
        MonitoringPolicy p=new MonitoringPolicy();p.reset(0);
        assertTrue(p.reserve(frame(1,10),10,10000));p.stepChanged(100);
        assertFalse(p.ready(1000,frame(2,1000)));
        assertFalse(p.ready(5100,frame(2,99)));
        assertFalse(p.reserve(frame(1,5100),5100,10000));
        assertTrue(p.reserve(frame(2,5100),5100,10000));
    }
    @Test public void rejectsContradictoryAnalysis(){
        try{AnalysisResult.validated(AnalysisResult.Status.completed,false,true,"a","b","c");fail();}catch(IllegalArgumentException expected){}
        try{AnalysisResult.validated(AnalysisResult.Status.completed,true,false,"a","b","c");fail();}catch(IllegalArgumentException expected){}
        try{AnalysisResult.validated(AnalysisResult.Status.uncertain,true,true,"a","b","c");fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void firstAutoObservationDoesNotAdvance(){
        TaskDefinition.Step step=new TaskDefinition.Step("one",1,"Fold","Expected","Evidence","Wrong",null);
        TaskStateManager m=new TaskStateManager(new TaskDefinition("t","Task","Context",java.util.Arrays.asList(step)));
        m.start();m.apply(m.beginCheck(),result(AnalysisResult.Status.completed),1,"ai",false);
        assertEquals(0,m.completedCount());assertEquals(TaskStateManager.State.ACTIVE,m.state());
        m.apply(m.beginCheck(),result(AnalysisResult.Status.completed),2,"ai",true);
        assertEquals(TaskStateManager.State.COMPLETED,m.state());
    }
}
