package com.seohyun.smartglassstream.assistant;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class TaskStateManagerTest {
    private TaskStateManager manager() {
        List<TaskDefinition.Step> steps=new ArrayList<>();
        for(int i=0;i<5;i++)steps.add(new TaskDefinition.Step("step"+i,i+1,"Fold","Expected","Evidence","Incorrect",null));
        return new TaskStateManager(new TaskDefinition("test","Test","Context",steps));
    }
    private AnalysisResult result(AnalysisResult.Status status) { return new AnalysisResult(status,"Observed","Feedback","Action"); }
    @Test public void startReset() {
        TaskStateManager m=manager();assertEquals(TaskStateManager.State.NOT_STARTED,m.state());assertNull(m.beginCheck());
        m.start();m.confirmManually(10);m.reset();assertEquals(0,m.index());assertEquals(0,m.completedCount());assertEquals(TaskStateManager.State.NOT_STARTED,m.state());
    }
    @Test public void onlyCompletedAdvances() {
        TaskStateManager m=manager();m.start();
        for(AnalysisResult.Status status:new AnalysisResult.Status[]{AnalysisResult.Status.incomplete,AnalysisResult.Status.possible_error,AnalysisResult.Status.uncertain}) {
            assertTrue(m.apply(m.beginCheck(),result(status),10));assertEquals(0,m.index());assertEquals(TaskStateManager.State.ACTIVE,m.state());
        }
        assertTrue(m.apply(m.beginCheck(),result(AnalysisResult.Status.completed),11));assertEquals(1,m.index());assertEquals(11,m.completedAt()[0]);
    }
    @Test public void duplicateAndReplayRejected() {
        TaskStateManager m=manager();m.start();TaskStateManager.Ticket t=m.beginCheck();assertNull(m.beginCheck());
        assertTrue(m.apply(t,result(AnalysisResult.Status.completed),10));assertFalse(m.apply(t,result(AnalysisResult.Status.completed),11));assertEquals(1,m.index());
    }
    @Test public void staleResetPreviousPauseAndManual() {
        for(int operation=0;operation<4;operation++) {
            TaskStateManager m=manager();m.start();m.confirmManually(1);TaskStateManager.Ticket t=m.beginCheck();
            if(operation==0)m.reset();if(operation==1)m.previous();if(operation==2)m.pause();if(operation==3)m.confirmManually(2);
            assertFalse(m.apply(t,result(AnalysisResult.Status.completed),10));assertFalse(m.fail(t));
        }
    }
    @Test public void staleFromAnotherTaskInstance() {
        TaskStateManager a=manager(),b=manager();a.start();b.start();
        TaskStateManager.Ticket stale=a.beginCheck();b.beginCheck();assertFalse(b.apply(stale,result(AnalysisResult.Status.completed),1));
    }
    @Test public void previousInvalidatesLaterCompletion() {
        TaskStateManager m=manager();m.start();m.confirmManually(1);m.confirmManually(2);m.previous();
        assertEquals(1,m.index());assertEquals(1,m.completedCount());assertEquals(0,m.completedAt()[1]);
    }
    @Test public void networkFailureCanRetryWithoutSkipping() {
        TaskStateManager m=manager();m.start();assertTrue(m.fail(m.beginCheck()));assertEquals(0,m.index());assertEquals(TaskStateManager.State.ERROR,m.state());
        assertNotNull(m.beginCheck());
    }
    @Test public void pauseBlocksManualAndChecking() {
        TaskStateManager m=manager();m.start();m.pause();m.confirmManually(1);assertEquals(0,m.completedCount());assertNull(m.beginCheck());m.resume();assertNotNull(m.beginCheck());
    }
    @Test public void completionAndReopeningLastStep() {
        TaskStateManager m=manager();m.start();for(int i=0;i<5;i++)m.confirmManually(i+1);
        assertEquals(TaskStateManager.State.COMPLETED,m.state());assertEquals(5,m.completedCount());assertNull(m.beginCheck());
        m.previous();assertEquals(4,m.index());assertEquals(4,m.completedCount());assertEquals(TaskStateManager.State.ACTIVE,m.state());
    }
    @Test public void restoreDoesNotRestoreInFlightOrInventProgress() {
        TaskStateManager m=manager();m.restore(new long[]{10,20,0,40,0},new String[]{"ai","manual",null,"ai",null},true);
        assertEquals(2,m.index());assertEquals(2,m.completedCount());assertEquals(TaskStateManager.State.PAUSED,m.state());
        long[] copy=m.completedAt();copy[0]=0;assertEquals(10,m.completedAt()[0]);
    }
    @Test public void frameFreshness() {
        FrameSnapshot f=new FrameSnapshot(new byte[]{1},1,0,100);
        assertTrue(f.fresh(3100));assertFalse(f.fresh(3101));assertFalse(f.fresh(99));
        byte[] copy=f.copyJpeg();copy[0]=4;assertEquals(1,f.copyJpeg()[0]);
    }
    @Test public void mockCompletionIsNotRecordedAsAi() {
        TaskStateManager m=manager();m.start();
        m.apply(m.beginCheck(),result(AnalysisResult.Status.completed),1,"mock");
        assertEquals("mock",m.completionSources()[0]);
        TaskStateManager restored=manager();restored.restore(m.completedAt(),m.completionSources(),true);
        assertEquals("mock",restored.completionSources()[0]);assertEquals(1,restored.index());
    }
    @Test public void mockOutcomesAndFailure() throws Exception {
        TaskStateManager m=manager();m.start();TaskStateManager.Ticket ticket=m.beginCheck();
        assertEquals(AnalysisResult.Status.uncertain,new MockAiAnalyzer(AnalysisResult.Status.uncertain,false).analyze(m.task,ticket,null).status);
        try { new MockAiAnalyzer(AnalysisResult.Status.completed,true).analyze(m.task,ticket,null);fail(); }
        catch(java.io.IOException expected) { }
    }
}

