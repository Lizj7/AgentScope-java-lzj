package com.agentscope.platform.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.agentscope.platform.runtime.RuntimeModels.PlatformEvent;
import com.agentscope.platform.service.RuntimeJournalService;

import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.TextBlockDeltaEvent;
import io.agentscope.core.event.ToolCallDeltaEvent;
import io.agentscope.core.event.ToolCallStartEvent;
import io.agentscope.core.event.ToolResultEndEvent;
import io.agentscope.core.event.ToolResultTextDeltaEvent;
import io.agentscope.core.message.ToolResultState;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import reactor.core.publisher.Sinks;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

class AgentScopeRuntimeStreamingTest {

    @Test
    void shouldPersistPartialTextBeforeModelCompletesAndFlushFinalToolEvents() throws Exception {
        RuntimeJournalService journal = mock(RuntimeJournalService.class);
        AgentScopeRuntime runtime =
                new AgentScopeRuntime(null, null, null, null, null, null, journal, null, null);
        Sinks.Many<AgentEvent> source = Sinks.many().unicast().onBackpressureBuffer();
        CompletableFuture<List<AgentEvent>> result =
                runtime.journalEvents(source.asFlux(), "session", "run").collectList().toFuture();
        source.tryEmitNext(new TextBlockDeltaEvent("reply", "block", "正在"));
        source.tryEmitNext(new TextBlockDeltaEvent("reply", "block", "分析"));

        verify(journal, timeout(2000)).persistEvents(eq("session"), eq("run"), anyList());
        assertThat(result.isDone()).isFalse();
        source.tryEmitNext(new ToolCallStartEvent("reply", "call", "search_customers"));
        source.tryEmitNext(
                new ToolResultEndEvent(
                        "reply", "call", "search_customers", ToolResultState.SUCCESS));
        source.tryEmitComplete();
        assertThat(result.get(2, TimeUnit.SECONDS)).hasSize(4);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PlatformEvent>> batches = ArgumentCaptor.forClass(List.class);
        verify(journal, org.mockito.Mockito.times(2))
                .persistEvents(eq("session"), eq("run"), batches.capture());
        assertThat(batches.getAllValues().get(0)).hasSize(1);
        assertThat(batches.getAllValues().get(0).get(0).payload().get("text")).isEqualTo("正在分析");
        assertThat(batches.getAllValues().get(1).get(1).payload().get("state"))
                .isEqualTo("SUCCESS");
    }

    @Test
    void shouldPersistToolArgumentsAndResultsForExpandableRecords() {
        RuntimeJournalService journal = mock(RuntimeJournalService.class);
        AgentScopeRuntime runtime =
                new AgentScopeRuntime(null, null, null, null, null, null, journal, null, null);
        runtime.journalEvents(
                        reactor.core.publisher.Flux.just(
                                new ToolCallDeltaEvent(
                                        "reply", "call", "lookup", "{\"code\":\"123\"}"),
                                new ToolResultTextDeltaEvent("reply", "call", "lookup", "found")),
                        "session",
                        "run")
                .collectList()
                .block();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PlatformEvent>> batches = ArgumentCaptor.forClass(List.class);
        verify(journal).persistEvents(eq("session"), eq("run"), batches.capture());
        assertThat(batches.getValue())
                .extracting(PlatformEvent::type)
                .containsExactly("TOOL_CALL_DELTA", "TOOL_RESULT_TEXT_DELTA");
        assertThat(batches.getValue().get(0).payload())
                .containsEntry("tool_call_id", "call")
                .containsEntry("delta", "{\"code\":\"123\"}");
        assertThat(batches.getValue().get(1).payload()).containsEntry("delta", "found");
    }
}
