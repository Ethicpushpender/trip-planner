package com.anandutsav.planner.ai.llm;

import com.anandutsav.planner.ai.PlannerAi;
import com.anandutsav.planner.ai.model.AiModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;

/** LLM-backed planner: renders a prompt template with the request context and asks for a typed result. */
public class LlmPlannerAi implements PlannerAi {
    private final LlmClient llm;
    private final PromptLibrary prompts;
    private final ObjectMapper mapper = new ObjectMapper();

    public LlmPlannerAi(LlmClient llm, PromptLibrary prompts) {
        this.llm = llm;
        this.prompts = prompts;
    }

    private <T> T run(String prompt, Object context, Class<T> type) {
        String json;
        try {
            json = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(context);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return llm.complete(prompts.get("system"), prompts.render(prompt, Map.of("context", json)), type);
    }

    @Override public TripAnalysis analyze(TripContext ctx) { return run("trip-analysis", ctx, TripAnalysis.class); }
    @Override public ItineraryPlan itinerary(TripContext ctx) { return run("itinerary", ctx, ItineraryPlan.class); }
    @Override public BudgetEstimate budget(TripContext ctx) { return run("budget", ctx, BudgetEstimate.class); }
    @Override public TransportPlan transport(TripContext ctx) { return run("transport", ctx, TransportPlan.class); }
    @Override public StayPlan accommodation(TripContext ctx) { return run("accommodation", ctx, StayPlan.class); }
    @Override public PackingPlan packing(TripContext ctx) { return run("packing", ctx, PackingPlan.class); }
    @Override public InvitationText invitation(InvitationContext ctx) { return run("invitation", ctx, InvitationText.class); }
    @Override public EventPlan event(EventContext ctx) { return run("event", ctx, EventPlan.class); }
}
