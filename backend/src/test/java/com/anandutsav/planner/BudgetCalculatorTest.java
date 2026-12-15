package com.anandutsav.planner;

import static org.assertj.core.api.Assertions.assertThat;

import com.anandutsav.planner.domain.Enums.*;
import com.anandutsav.planner.domain.Expense;
import com.anandutsav.planner.service.BudgetCalculator;
import com.anandutsav.planner.service.BudgetCalculator.BudgetSummary;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class BudgetCalculatorTest {
    private final BudgetCalculator calc = new BudgetCalculator();

    private static Expense line(ExpenseCategory category, CostBasis basis, String unit) {
        Expense e = new Expense();
        e.setCategory(category);
        e.setDescription(category.name());
        e.setBasis(basis);
        e.setUnitAmount(new BigDecimal(unit));
        return e;
    }

    /** The brief's example: 25 people at Rs. 2,500 each is a Rs. 62,500 budget. */
    private List<Expense> vrindavan() {
        return List.of(
                line(ExpenseCategory.TRANSPORTATION, CostBasis.FIXED, "20000"),
                line(ExpenseCategory.ACCOMMODATION, CostBasis.FIXED, "12000"),
                line(ExpenseCategory.FOOD, CostBasis.PER_PERSON_PER_DAY, "350"),
                line(ExpenseCategory.LOCAL_TRANSPORT, CostBasis.PER_PERSON, "100"),
                line(ExpenseCategory.GUIDE, CostBasis.PER_DAY, "1500"));
    }

    @Test
    void totalsPerPersonPerDayAndCategories() {
        BudgetSummary b = calc.summarize(vrindavan(), 25, 2, new BigDecimal("62500"), 0, 0);
        // 20000 + 12000 + 350*25*2 + 100*25 + 1500*2 = 55000
        assertThat(b.subtotal()).isEqualByComparingTo("55000");
        assertThat(b.total()).isEqualByComparingTo("55000");
        assertThat(b.perPerson()).isEqualByComparingTo("2200");
        assertThat(b.perDay()).isEqualByComparingTo("27500");
        assertThat(b.byCategory()).hasSize(5);
        assertThat(b.byCategory().get(2).planned()).isEqualByComparingTo("17500");
        assertThat(b.utilizationPercent()).isEqualTo(88.0);
        assertThat(b.withinBudget()).isTrue();
        assertThat(b.headroomAmount()).isEqualByComparingTo("7500");
        assertThat(b.overrunAmount()).isEqualByComparingTo("0");
    }

    @Test
    void contingencyAndAdvanceAreAppliedToTheTotal() {
        BudgetSummary b = calc.summarize(vrindavan(), 25, 2, new BigDecimal("62500"), 10, 30);
        assertThat(b.contingencyAmount()).isEqualByComparingTo("5500");
        assertThat(b.total()).isEqualByComparingTo("60500");
        assertThat(b.advanceAmount()).isEqualByComparingTo("18150");
        assertThat(b.remainingAmount()).isEqualByComparingTo("42350");
        assertThat(b.advancePerPerson()).isEqualByComparingTo("726");
        assertThat(b.perPerson()).isEqualByComparingTo("2420");
    }

    @Test
    void changingGroupSizeRecalculatesScaledLinesOnly() {
        BudgetSummary small = calc.summarize(vrindavan(), 25, 2, null, 0, 0);
        BudgetSummary large = calc.summarize(vrindavan(), 40, 2, null, 0, 0);
        // Per-person lines grow by 15 people: food 350*15*2 + local 100*15 = 12000. Fixed and per-day lines do not move.
        assertThat(large.subtotal().subtract(small.subtotal())).isEqualByComparingTo("12000");
        assertThat(large.perPerson()).isEqualByComparingTo("1675");
        assertThat(large.budgetSet()).isFalse();
        assertThat(large.utilizationPercent()).isNull();
    }

    @Test
    void overrunIsHighlighted() {
        BudgetSummary b = calc.summarize(vrindavan(), 25, 2, new BigDecimal("50000"), 0, 0);
        assertThat(b.withinBudget()).isFalse();
        assertThat(b.overrunAmount()).isEqualByComparingTo("5000");
        assertThat(b.utilizationPercent()).isEqualTo(110.0);
    }

    @Test
    void vendorQuotationReplacesEstimateAndCountsAsVerified() {
        List<Expense> lines = vrindavan();
        Expense bus = lines.get(0);
        bus.setQuotedAmount(new BigDecimal("23500"));
        bus.setStatus(CostStatus.QUOTED);
        bus.setActualAmount(new BigDecimal("23000"));
        BudgetSummary b = calc.summarize(lines, 25, 2, null, 0, 0);
        assertThat(b.lines().get(0).estimatedAmount()).isEqualByComparingTo("20000");
        assertThat(b.lines().get(0).plannedAmount()).isEqualByComparingTo("23500");
        assertThat(b.lines().get(0).verified()).isTrue();
        assertThat(b.subtotal()).isEqualByComparingTo("58500");
        assertThat(b.verifiedAmount()).isEqualByComparingTo("23500");
        assertThat(b.unverifiedAmount()).isEqualByComparingTo("35000");
        assertThat(b.actualTotal()).isEqualByComparingTo("23000");
    }

    @Test
    void emptyBudgetIsAllZeroes() {
        BudgetSummary b = calc.summarize(List.of(), 0, 0, BigDecimal.ZERO, 10, 30);
        assertThat(b.total()).isEqualByComparingTo("0");
        assertThat(b.perPerson()).isEqualByComparingTo("0");
        assertThat(b.withinBudget()).isTrue();
    }
}
