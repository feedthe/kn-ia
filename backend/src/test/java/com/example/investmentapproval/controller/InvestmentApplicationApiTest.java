package com.example.investmentapproval.controller;

import com.example.investmentapproval.domain.OutboxEvent;
import com.example.investmentapproval.messaging.OutboxRelay;
import com.example.investmentapproval.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end behaviour through HTTP: security, validation, approval rules, persistence and events. */
class InvestmentApplicationApiTest extends IntegrationTest {

    private static final String CATEGORY_IT = "IT";
    private static final String COST_CENTER_IT_WORKPLACE = "IT-100";
    private static final String COST_CENTER_SOFTWARE_LICENSES = "SW-100";

    @Autowired
    MockMvc mvc;

    @Autowired
    OutboxRelay outboxRelay;

    @Nested
    class Creating {

        @Test
        void requesterCreatesApplicationAndRequiredApprovalsComeFromAmount() throws Exception {
            create("alice", validBody("2500.00"))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", endsWith("/api/v1/applications/1")))
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.requiredApprovals").value(3))
                    .andExpect(jsonPath("$.approvalCount").value(0))
                    .andExpect(jsonPath("$.requester").value("alice"))
                    .andExpect(jsonPath("$.amount").value(2500.00))
                    .andExpect(jsonPath("$.category.code").value("IT"))
                    .andExpect(jsonPath("$.category.name").value("IT Equipment"))
                    .andExpect(jsonPath("$.costCenter.code").value("IT-100"))
                    .andExpect(jsonPath("$.costCenter.name").value("Workplace IT"))
                    .andExpect(jsonPath("$.decisions", hasSize(0)))
                    .andExpect(jsonPath("$.finalizedAt").value(nullValue()));
        }

        @Test
        void costCenterMustBelongToSelectedCategory() throws Exception {
            String body = """
                    {"title":"Laptops","description":"Refresh","amount":100,"currency":"EUR",
                     "categoryCode":"%s","costCenterCode":"%s"}""".formatted(CATEGORY_IT, COST_CENTER_SOFTWARE_LICENSES);

            create("alice", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.costCenterCode").value(
                            "Cost center SW-100 does not belong to category IT"));
        }

        @Test
        void unknownCostCenterIsRejected() throws Exception {
            create("alice", validBody("100").replace("IT-100", "XX-999"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.costCenterCode").value("Unknown cost center XX-999"));
        }

        @Test
        void invalidFieldsAreReportedTogether() throws Exception {
            String body = """
                    {"title":"  ","description":"Refresh","amount":0,"currency":"eur",
                     "categoryCode":"IT","costCenterCode":"IT-100"}""";

            create("alice", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("Validation failed"))
                    .andExpect(jsonPath("$.errors.title").value(notNullValue()))
                    .andExpect(jsonPath("$.errors.amount").value("must be at least 0.01"))
                    .andExpect(jsonPath("$.errors.currency").value(notNullValue()));
        }

        @Test
        void amountWithMoreThanTwoDecimalsIsRejected() throws Exception {
            create("alice", validBody("100.001"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.amount").value(notNullValue()));
        }

        @Test
        void amountAboveTheSupportedMaximumIsRejectedNotAServerError() throws Exception {
            // 13 integer digits: ceil(amount / 1000) would no longer fit an int.
            create("alice", validBody("1000000000000"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.amount").value(notNullValue()));
        }

        @Test
        void largestSupportedAmountIsAccepted() throws Exception {
            create("alice", validBody("999999999999.99"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.requiredApprovals").value(1_000_000_000));
        }

        @Test
        void unsupportedCurrencyIsRejected() throws Exception {
            String body = validBody("100").replace("\"EUR\"", "\"JPY\"");

            create("alice", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.currency").value("Currency JPY is not supported"));
        }

        @Test
        void approverWithoutRequesterRoleCannotCreate() throws Exception {
            create("carol", validBody("100")).andExpect(status().isForbidden());
        }
    }

    @Nested
    class Authentication {

        @Test
        void requestsWithoutCredentialsAreRejected() throws Exception {
            mvc.perform(get("/api/v1/applications"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().exists("WWW-Authenticate"));
        }

        @Test
        void webUiRequestsGetNoBrowserLoginChallenge() throws Exception {
            mvc.perform(get("/api/v1/applications").header("X-Requested-With", "XMLHttpRequest"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().doesNotExist("WWW-Authenticate"));
        }

        @Test
        void wrongPasswordIsRejected() throws Exception {
            mvc.perform(get("/api/v1/me").with(httpBasic("alice", "wrong")))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void currentUserEndpointReturnsRoles() throws Exception {
            mvc.perform(get("/api/v1/me").with(httpBasic("frank", "secret")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("frank"))
                    .andExpect(jsonPath("$.roles[0]").value("APPROVER"))
                    .andExpect(jsonPath("$.roles[1]").value("REQUESTER"));
        }

        @Test
        void healthIsPublic() throws Exception {
            mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        }

        @Test
        void metricsAreForOperatorsOnly() throws Exception {
            mvc.perform(get("/actuator/metrics").with(httpBasic("alice", "secret")))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/actuator/metrics").with(httpBasic("carol", "secret")))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/actuator/metrics").with(httpBasic("olivia", "secret")))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    class Deciding {

        @Test
        void approvedOnceRequiredApprovalsAreReachedAndEventIsPublishedOnce() throws Exception {
            long id = createdId("alice", "1500"); // needs 2 approvals

            decide("carol", id, "APPROVE", null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.approvalCount").value(1))
                    .andExpect(jsonPath("$.canDecide").value(false));
            assertThat(outboxRelay.publishPending()).as("nothing to publish while pending").isZero();

            decide("dave", id, "APPROVE", "Looks good")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("APPROVED"))
                    .andExpect(jsonPath("$.approvalCount").value(2))
                    .andExpect(jsonPath("$.finalizedAt").value(notNullValue()))
                    .andExpect(jsonPath("$.decisions[1].approver").value("dave"))
                    .andExpect(jsonPath("$.decisions[1].comment").value("Looks good"));

            assertThat(outboxRelay.publishPending()).isEqualTo(1);
            assertThat(outboxRelay.publishPending()).as("already delivered").isZero();

            OutboxEvent event = eventPublisher.published().getFirst();
            assertThat(event.getEventType()).isEqualTo("investment-application.approved");
            assertThat(event.getAggregateId()).isEqualTo(id);
            assertThat(JsonPath.<String>read(event.getPayload(), "$.requester")).isEqualTo("alice");
            assertThat(JsonPath.<String>read(event.getPayload(), "$.status")).isEqualTo("APPROVED");
            assertThat(JsonPath.<String>read(event.getPayload(), "$.costCenterCode")).isEqualTo("IT-100");
            assertThat(JsonPath.<String>read(event.getPayload(), "$.eventId")).isEqualTo(event.getId().toString());
        }

        @Test
        void singleRejectionRejectsAndFurtherDecisionsConflict() throws Exception {
            long id = createdId("alice", "3000"); // needs 3 approvals

            decide("carol", id, "APPROVE", null).andExpect(status().isOk());
            decide("dave", id, "REJECT", "Not in this year's budget")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("REJECTED"))
                    .andExpect(jsonPath("$.decisions", hasSize(2)))
                    .andExpect(jsonPath("$.decisions[0].decision").value("APPROVE"))
                    .andExpect(jsonPath("$.decisions[1].decision").value("REJECT"));

            decide("erin", id, "APPROVE", null)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("Application 1 is already REJECTED"));

            outboxRelay.publishPending();
            assertThat(eventPublisher.published())
                    .extracting(OutboxEvent::getEventType)
                    .containsExactly("investment-application.rejected");
        }

        @Test
        void approverCannotDecideTwice() throws Exception {
            long id = createdId("alice", "1500");
            decide("carol", id, "APPROVE", null).andExpect(status().isOk());

            decide("carol", id, "APPROVE", null).andExpect(status().isConflict());
        }

        @Test
        void requesterCannotApproveOwnApplicationEvenWithApproverRole() throws Exception {
            long id = createdId("frank", "500");

            getAs(id, "frank").andExpect(jsonPath("$.canDecide").value(false));
            decide("frank", id, "APPROVE", null)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.detail").value("Requesters cannot decide on their own investment application"));
        }

        @Test
        void requesterRoleCannotDecide() throws Exception {
            long id = createdId("alice", "500");

            decide("bob", id, "APPROVE", null).andExpect(status().isForbidden());
        }

        @Test
        void decisionMustBeApproveOrReject() throws Exception {
            long id = createdId("alice", "500");

            mvc.perform(post("/api/v1/applications/{id}/decisions", id).with(httpBasic("carol", "secret"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"MAYBE\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void decidingOnUnknownApplicationReturnsNotFound() throws Exception {
            decide("carol", 999, "APPROVE", null).andExpect(status().isNotFound());
        }

        @Test
        void eventStaysInOutboxWhileBrokerIsDownAndIsDeliveredLater() throws Exception {
            long id = createdId("alice", "800");
            decide("carol", id, "APPROVE", null).andExpect(status().isOk());

            eventPublisher.failNext(1);
            assertThat(outboxRelay.publishPending()).isZero();
            assertThat(eventPublisher.published()).isEmpty();

            assertThat(outboxRelay.publishPending()).isEqualTo(1);
            assertThat(eventPublisher.published()).hasSize(1);
        }
    }

    @Nested
    class Querying {

        @Test
        void requestersSeeOnlyTheirOwnApplications() throws Exception {
            long alices = createdId("alice", "100");
            createdId("bob", "200");

            list("alice", "")
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].requester").value("alice"));
            getAs(alices, "bob").andExpect(status().isNotFound());
        }

        @Test
        void approversSeeAllApplicationsAndCanFilterByStatus() throws Exception {
            long approved = createdId("alice", "100");
            createdId("bob", "200");
            decide("carol", approved, "APPROVE", null).andExpect(status().isOk());

            list("dave", "").andExpect(jsonPath("$.totalElements").value(2));
            list("dave", "status=APPROVED")
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].id").value(approved))
                    .andExpect(jsonPath("$.content[0].canDecide").value(false));
            list("dave", "status=PENDING")
                    .andExpect(jsonPath("$.content[0].canDecide").value(true));
        }

        @Test
        void listIsPagedNewestFirst() throws Exception {
            createdId("alice", "100");
            createdId("alice", "200");
            long newest = createdId("alice", "300");

            list("alice", "page=0&size=2")
                    .andExpect(jsonPath("$.content", hasSize(2)))
                    .andExpect(jsonPath("$.content[0].id").value(newest))
                    .andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.totalPages").value(2));
            list("alice", "page=1&size=2")
                    .andExpect(jsonPath("$.content", hasSize(1)));
        }

        @Test
        void pageSizeIsBounded() throws Exception {
            list("alice", "size=1000").andExpect(status().isBadRequest());
        }

        @Test
        void unknownStatusFilterIsBadRequest() throws Exception {
            list("alice", "status=WHATEVER").andExpect(status().isBadRequest());
        }

        @Test
        void catalogListsCategoriesWithCostCentersAndCurrencies() throws Exception {
            mvc.perform(get("/api/v1/catalog").with(httpBasic("alice", "secret")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.categories", hasSize(4)))
                    .andExpect(jsonPath("$.categories[?(@.code == 'IT')].costCenters[*].code")
                            .value(containsInAnyOrder("IT-100", "IT-200")))
                    .andExpect(jsonPath("$.currencies[0]").value("EUR"));
        }
    }

    // --- helpers -----------------------------------------------------------------------------

    private static String validBody(String amount) {
        return """
                {"title":"New laptops","description":"Replacement of 5-year-old devices","amount":%s,
                 "currency":"EUR","categoryCode":"%s","costCenterCode":"%s"}"""
                .formatted(amount, CATEGORY_IT, COST_CENTER_IT_WORKPLACE);
    }

    private ResultActions create(String user, String body) throws Exception {
        return mvc.perform(post("/api/v1/applications").with(httpBasic(user, "secret"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createdId(String user, String amount) throws Exception {
        String response = create(user, validBody(amount))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(response, "$.id").longValue();
    }

    private ResultActions decide(String user, long id, String decision, String comment) throws Exception {
        String body = comment == null
                ? "{\"decision\":\"%s\"}".formatted(decision)
                : "{\"decision\":\"%s\",\"comment\":\"%s\"}".formatted(decision, comment);
        return mvc.perform(post("/api/v1/applications/{id}/decisions", id).with(httpBasic(user, "secret"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions getAs(long id, String user) throws Exception {
        return mvc.perform(get("/api/v1/applications/{id}", id).with(httpBasic(user, "secret")));
    }

    private ResultActions list(String user, String query) throws Exception {
        return mvc.perform(get("/api/v1/applications?" + query).with(httpBasic(user, "secret")));
    }
}
