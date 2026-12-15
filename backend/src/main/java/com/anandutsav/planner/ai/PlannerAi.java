package com.anandutsav.planner.ai;

import com.anandutsav.planner.ai.model.AiModels.*;

/** The eight AI operations of the planner. Implemented by the LLM-backed planner and by the mock planner. */
public interface PlannerAi {
    TripAnalysis analyze(TripContext ctx);
    ItineraryPlan itinerary(TripContext ctx);
    BudgetEstimate budget(TripContext ctx);
    TransportPlan transport(TripContext ctx);
    StayPlan accommodation(TripContext ctx);
    PackingPlan packing(TripContext ctx);
    InvitationText invitation(InvitationContext ctx);
    EventPlan event(EventContext ctx);
}
