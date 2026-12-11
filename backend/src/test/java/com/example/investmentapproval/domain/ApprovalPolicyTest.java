package com.example.investmentapproval.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ApprovalPolicyTest {

    @ParameterizedTest(name = "{0} needs {1} approval(s)")
    @CsvSource({
            "0.01,     1",
            "999.99,   1",
            "1000,     1",   // "up to 1,000" includes 1,000 itself
            "1000.00,  1",   // scale does not matter
            "1000.01,  2",   // one cent over starts the next thousand
            "2000,     2",
            "2000.01,  3",
            "3000,     3",
            "10500,    11",
            "999999999999.99, 1000000000",   // the largest amount the API accepts still fits an int
    })
    void oneApproverForEveryStartedThousand(BigDecimal amount, int expectedApprovals) {
        assertThat(ApprovalPolicy.requiredApprovals(amount)).isEqualTo(expectedApprovals);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "-1000"})
    void rejectsNonPositiveAmounts(BigDecimal amount) {
        assertThatIllegalArgumentException().isThrownBy(() -> ApprovalPolicy.requiredApprovals(amount));
    }

    @Test
    void rejectsMissingAmount() {
        assertThatIllegalArgumentException().isThrownBy(() -> ApprovalPolicy.requiredApprovals(null));
    }
}
