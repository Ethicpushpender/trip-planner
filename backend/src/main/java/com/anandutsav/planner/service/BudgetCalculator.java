package com.anandutsav.planner.service;

import static com.anandutsav.planner.common.Money.*;

import com.anandutsav.planner.domain.Enums.*;
import com.anandutsav.planner.domain.Expense;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Pure budget arithmetic for trips and events. No persistence, so it is trivially unit-testable. */
@Component
public class BudgetCalculator {

    public record Line(Long id, ExpenseCategory category, String description, CostBasis basis, BigDecimal unitAmount,
                       BigDecimal estimatedAmount, BigDecimal quotedAmount, BigDecimal plannedAmount, BigDecimal actualAmount,
                       CostStatus status, boolean verified, Source source, Long vendorId, String vendorName, String notes) {}

    public record CategoryTotal(ExpenseCategory category, BigDecimal planned, BigDecimal actual, double sharePercent) {}

    public record BudgetSummary(
            int people, int days, List<Line> lines, List<CategoryTotal> byCategory,
            BigDecimal subtotal, double contingencyPercent, BigDecimal contingencyAmount, BigDecimal total,
            BigDecimal perPerson, BigDecimal perDay,
            double advancePercent, BigDecimal advanceAmount, BigDecimal advancePerPerson, BigDecimal remainingAmount,
            BigDecimal budget, Double utilizationPercent, boolean budgetSet, boolean withinBudget, BigDecimal overrunAmount, BigDecimal headroomAmount,
            /** Portion of the subtotal backed by a vendor quotation or confirmed booking. */
            BigDecimal verifiedAmount,
            /** Portion of the subtotal that is still an unverified estimate. */
            BigDecimal unverifiedAmount,
            BigDecimal actualTotal) {}

    /** Estimated amount of one line for the given group size and trip length. */
    public BigDecimal estimate(Expense e, int people, int days) {
        long multiplier = switch (e.getBasis()) {
            case FIXED -> 1L;
            case PER_PERSON -> people;
            case PER_DAY -> days;
            case PER_PERSON_PER_DAY -> (long) people * days;
        };
        return round(nz(e.getUnitAmount()).multiply(BigDecimal.valueOf(multiplier)));
    }

    public BudgetSummary summarize(List<Expense> expenses, int people, int days, BigDecimal budget, double contingencyPercent, double advancePercent) {
        people = Math.max(1, people);
        days = Math.max(1, days);
        List<Line> lines = new ArrayList<>();
        Map<ExpenseCategory, BigDecimal[]> totals = new LinkedHashMap<>();
        BigDecimal subtotal = BigDecimal.ZERO, verified = BigDecimal.ZERO, actual = BigDecimal.ZERO;

        for (Expense e : expenses) {
            BigDecimal estimated = estimate(e, people, days);
            BigDecimal planned = e.getQuotedAmount() != null ? round(e.getQuotedAmount()) : estimated;
            boolean isVerified = e.getStatus() != CostStatus.ESTIMATE;
            lines.add(new Line(e.getId(), e.getCategory(), e.getDescription(), e.getBasis(), e.getUnitAmount(), estimated, e.getQuotedAmount(),
                    planned, e.getActualAmount(), e.getStatus(), isVerified, e.getSource(), e.getVendorId(), e.getVendorName(), e.getNotes()));
            subtotal = subtotal.add(planned);
            if (isVerified) verified = verified.add(planned);
            actual = actual.add(nz(e.getActualAmount()));
            BigDecimal[] t = totals.computeIfAbsent(e.getCategory(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            t[0] = t[0].add(planned);
            t[1] = t[1].add(nz(e.getActualAmount()));
        }

        List<CategoryTotal> byCategory = new ArrayList<>();
        for (var entry : totals.entrySet()) {
            double share = subtotal.signum() == 0 ? 0 : entry.getValue()[0].multiply(BigDecimal.valueOf(100)).divide(subtotal, 1, RoundingMode.HALF_UP).doubleValue();
            byCategory.add(new CategoryTotal(entry.getKey(), round(entry.getValue()[0]), round(entry.getValue()[1]), share));
        }

        BigDecimal contingency = pct(subtotal, contingencyPercent);
        BigDecimal total = round(subtotal.add(contingency));
        BigDecimal advance = pct(total, advancePercent);
        boolean budgetSet = budget != null && budget.signum() > 0;
        Double utilization = budgetSet ? total.multiply(BigDecimal.valueOf(100)).divide(budget, 1, RoundingMode.HALF_UP).doubleValue() : null;
        BigDecimal difference = budgetSet ? total.subtract(budget) : BigDecimal.ZERO;

        return new BudgetSummary(people, days, lines, byCategory,
                round(subtotal), contingencyPercent, contingency, total,
                div(total, people), div(total, days),
                advancePercent, advance, div(advance, people), round(total.subtract(advance)),
                budgetSet ? round(budget) : null, utilization, budgetSet, !budgetSet || difference.signum() <= 0,
                difference.signum() > 0 ? round(difference) : BigDecimal.ZERO.setScale(2),
                budgetSet && difference.signum() < 0 ? round(difference.negate()) : BigDecimal.ZERO.setScale(2),
                round(verified), round(subtotal.subtract(verified)), round(actual));
    }
}
