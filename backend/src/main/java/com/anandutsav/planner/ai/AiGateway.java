package com.anandutsav.planner.ai;

import com.anandutsav.planner.ai.llm.AnthropicLlmClient;
import com.anandutsav.planner.ai.llm.LlmPlannerAi;
import com.anandutsav.planner.ai.llm.PromptLibrary;
import com.anandutsav.planner.ai.mock.MockPlannerAi;
import com.anandutsav.planner.ai.model.AiModels.*;
import com.anandutsav.planner.common.Errors.AiException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Single entry point to AI for the rest of the application. Chooses live or mock mode from configuration,
 * validates every result and retries once when a live result fails validation.
 */
@Service
public class AiGateway {
    private static final Logger log = LoggerFactory.getLogger(AiGateway.class);
    public static final String MOCK = "MOCK";
    public static final String LIVE = "LIVE";

    private final PlannerAi planner;
    private final AiOutputValidator validator;
    private final AiStatus status;

    @org.springframework.beans.factory.annotation.Autowired
    public AiGateway(AiProperties props, PromptLibrary prompts, AiOutputValidator validator) {
        this.validator = validator;
        if (props.live()) {
            this.planner = new LlmPlannerAi(new AnthropicLlmClient(props), prompts);
            this.status = new AiStatus(LIVE, "anthropic", props.model(), "Live AI generation is on. Suggestions are still unverified until you confirm them.");
            log.info("AI mode: LIVE (provider=anthropic, model={})", props.model());
        } else {
            this.planner = new MockPlannerAi();
            String why = "anthropic".equalsIgnoreCase(props.provider())
                    ? "LLM_PROVIDER is anthropic but LLM_API_KEY is not set."
                    : "No LLM provider is configured.";
            this.status = new AiStatus(MOCK, "mock", null, why + " Plans come from the built-in rule-based mock generator and contain no destination-specific knowledge.");
            log.warn("AI mode: MOCK DEVELOPMENT MODE. {} Set LLM_PROVIDER=anthropic and LLM_API_KEY to enable live generation.", why);
        }
    }

    /** Test seam: run the gateway over any planner. */
    public AiGateway(PlannerAi planner, AiOutputValidator validator, AiStatus status) {
        this.planner = planner;
        this.validator = validator;
        this.status = status;
    }

    public AiStatus status() { return status; }
    public String mode() { return status.mode(); }

    public TripAnalysis analyze(TripContext c) { return run("trip analysis", () -> planner.analyze(c), validator::analysis); }
    public ItineraryPlan itinerary(TripContext c) { return run("itinerary", () -> planner.itinerary(c), p -> validator.itinerary(p, c.days())); }
    public BudgetEstimate budget(TripContext c) { return run("budget", () -> planner.budget(c), b -> validator.expenseLines(b == null ? null : b.lines())); }
    public TransportPlan transport(TripContext c) { return run("transport", () -> planner.transport(c), validator::transport); }
    public StayPlan accommodation(TripContext c) { return run("accommodation", () -> planner.accommodation(c), p -> validator.stay(p, !"NONE".equals(c.accommodationType()) && c.nights() > 0)); }
    public PackingPlan packing(TripContext c) { return run("packing list", () -> planner.packing(c), validator::packing); }
    public InvitationText invitation(InvitationContext c) { return run("invitation", () -> planner.invitation(c), validator::invitation); }
    public EventPlan event(EventContext c) { return run("event plan", () -> planner.event(c), validator::event); }

    private <T> T run(String operation, Supplier<T> call, Consumer<T> validate) {
        int attempts = LIVE.equals(status.mode()) ? 2 : 1;
        AiException last = null;
        for (int i = 1; i <= attempts; i++) {
            try {
                T result = call.get();
                validate.accept(result);
                return result;
            } catch (AiException e) {
                last = e;
                log.warn("AI {} attempt {}/{} failed: {}", operation, i, attempts, e.getMessage());
            } catch (RuntimeException e) {
                last = new AiException("AI " + operation + " failed unexpectedly.", e);
                log.error("AI {} attempt {}/{} failed", operation, i, attempts, e);
            }
        }
        throw last;
    }
}
