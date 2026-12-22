package com.textilequote.quotation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static com.textilequote.quotation.QuotationFixtures.machineLine;
import static com.textilequote.quotation.QuotationFixtures.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuotationWorkflowIT extends AbstractIntegrationTest {

    @Autowired
    QuotationWorkflowService workflowService;
    @Autowired
    QuotationVersionRepository versionRepository;
    @Autowired
    TransactionTemplate tx;

    QuotationFixtures fx;

    @BeforeEach
    void setUp() {
        fx = new QuotationFixtures(api);
    }

    record Setup(TestApi.Session owner, TestApi.Session manager, TestApi.Session exec, long customer, long machine) {
    }

    Setup setup(String name, boolean approvalRequired) throws Exception {
        TestApi.Session owner = api.registerCompany(name);
        String t = owner.accessToken();
        if (approvalRequired) {
            ObjectNode settings = (ObjectNode) api.get("/api/v1/company/settings", t).data().deepCopy();
            settings.put("approvalRequired", true);
            assertThat(api.put("/api/v1/company/settings", t, settings).status()).isEqualTo(200);
        }
        long customer = fx.customer(t, "Workflow Customer", "27", "IN").path("id").asLong();
        long machine = fx.machine(t, "Workflow Machine", "100000", "18", "TAX_EXCLUSIVE").path("id").asLong();
        return new Setup(owner, api.createEmployee(t, "SALES_MANAGER"), api.createEmployee(t, "SALES_EXECUTIVE"),
                customer, machine);
    }

    static String status(TestApi.Response r) {
        return r.data().path("status").asText();
    }

    @Test
    void approvalIssueSendAndAccept() throws Exception {
        Setup s = setup("Approval Co", true);
        String exec = s.exec().accessToken();
        String manager = s.manager().accessToken();
        JsonNode q = api.post("/api/v1/quotations", exec, request(s.customer(), machineLine(s.machine(), "1"))).data();
        long id = q.path("id").asLong();
        assertThat(q.path("actions").path("canIssue").asBoolean()).isFalse();
        assertThat(api.post("/api/v1/quotations/" + id + "/issue", exec, null).status()).isEqualTo(403);

        long managerId = s.manager().user().path("id").asLong();
        var submitted = api.post("/api/v1/quotations/" + id + "/submit", exec, Map.of("approverId", managerId, "comment", "Please approve"));
        assertThat(status(submitted)).isEqualTo("PENDING_APPROVAL");
        // editing while pending is not allowed
        Map<String, Object> edit = request(s.customer(), machineLine(s.machine(), "2"));
        edit.put("version", submitted.data().path("version").asLong());
        assertThat(api.put("/api/v1/quotations/" + id, exec, edit).status()).isEqualTo(409);

        JsonNode pending = api.get("/api/v1/approvals?status=PENDING", manager).data().path("content");
        assertThat(pending.size()).isEqualTo(1);
        assertThat(pending.get(0).path("canDecide").asBoolean()).isTrue();
        long approvalId = pending.get(0).path("id").asLong();
        // the executive has no approval permission
        assertThat(api.post("/api/v1/approvals/" + approvalId + "/approve", exec, null).status()).isEqualTo(403);
        // rejection needs a reason, then returns the quotation to draft
        assertThat(api.post("/api/v1/approvals/" + approvalId + "/reject", manager, Map.of("reason", " ")).status()).isEqualTo(400);
        var rejected = api.post("/api/v1/approvals/" + approvalId + "/reject", manager, Map.of("reason", "Discount too high"));
        assertThat(status(rejected)).isEqualTo("DRAFT");

        edit.put("version", rejected.data().path("version").asLong());
        assertThat(api.put("/api/v1/quotations/" + id, exec, edit).status()).isEqualTo(200);
        api.post("/api/v1/quotations/" + id + "/submit", exec, null);
        long second = api.get("/api/v1/approvals?status=PENDING", manager).data().path("content").get(0).path("id").asLong();
        var approved = api.post("/api/v1/approvals/" + second + "/approve", manager, Map.of("comment", "OK"));
        assertThat(status(approved)).isEqualTo("APPROVED");
        assertThat(api.post("/api/v1/approvals/" + second + "/approve", manager, null).status()).isEqualTo(409);

        // the creator may issue an approved quotation
        var issued = api.post("/api/v1/quotations/" + id + "/issue", exec, null);
        assertThat(status(issued)).isEqualTo("ISSUED");
        assertThat(issued.data().path("current").path("locked").asBoolean()).isTrue();
        assertThat(issued.data().path("current").path("issuedBy").path("name").asText()).isNotBlank();
        assertThat(issued.data().path("actions").path("canEdit").asBoolean()).isFalse();

        // issued versions are frozen
        edit.put("version", issued.data().path("version").asLong());
        assertThat(api.put("/api/v1/quotations/" + id, exec, edit).status()).isEqualTo(409);
        String snapshot = tx.execute(st -> versionRepository.findByQuotationIdAndVersionNo(id, 1).orElseThrow().getSnapshotJson());
        assertThat(snapshot).contains("\"quotationNumber\"").contains("Workflow Machine").doesNotContain("internalNotes\":\"");

        assertThat(status(api.post("/api/v1/quotations/" + id + "/status", exec, Map.of("status", "SENT")))).isEqualTo("SENT");
        assertThat(status(api.post("/api/v1/quotations/" + id + "/status", exec, Map.of("status", "VIEWED")))).isEqualTo("VIEWED");
        assertThat(api.post("/api/v1/quotations/" + id + "/status", exec, Map.of("status", "REJECTED")).status()).isEqualTo(400);
        assertThat(status(api.post("/api/v1/quotations/" + id + "/status", exec, Map.of("status", "ACCEPTED", "comment", "PO received")))).isEqualTo("ACCEPTED");
        // accepted is terminal
        assertThat(api.post("/api/v1/quotations/" + id + "/revise", exec, null).status()).isEqualTo(409);
        assertThat(api.post("/api/v1/quotations/" + id + "/cancel", exec, Map.of("reason", "x")).status()).isEqualTo(409);

        JsonNode history = api.get("/api/v1/quotations/" + id + "/history", exec).data();
        assertThat(history.get(history.size() - 1).path("toStatus").asText()).isEqualTo("ACCEPTED");
        assertThat(api.get("/api/v1/quotations/" + id + "/approvals", exec).data().size()).isEqualTo(2);
    }

    @Test
    void nobodyApprovesTheirOwnQuotationButApproversMayIssueDirectly() throws Exception {
        Setup s = setup("Self Co", true);
        String owner = s.owner().accessToken();
        long id = api.post("/api/v1/quotations", owner, request(s.customer(), machineLine(s.machine(), "1"))).data().path("id").asLong();
        api.post("/api/v1/quotations/" + id + "/submit", owner, null);
        JsonNode pending = api.get("/api/v1/approvals?status=PENDING", owner).data().path("content").get(0);
        assertThat(pending.path("canDecide").asBoolean()).isFalse();
        assertThat(api.post("/api/v1/approvals/" + pending.path("id").asLong() + "/approve", owner, null).status()).isEqualTo(403);
        assertThat(status(api.post("/api/v1/quotations/" + id + "/withdraw", owner, null))).isEqualTo("DRAFT");

        // owner holds ISSUE + APPROVE, so a draft can be issued without separate approval
        assertThat(status(api.post("/api/v1/quotations/" + id + "/issue", owner, null))).isEqualTo("ISSUED");

        // an empty quotation cannot be issued
        long empty = api.post("/api/v1/quotations", owner, request(s.customer())).data().path("id").asLong();
        assertThat(api.post("/api/v1/quotations/" + empty + "/issue", owner, null).status()).isEqualTo(400);
    }

    @Test
    void revisionsKeepIssuedVersionsImmutable() throws Exception {
        Setup s = setup("Revision Co", false);
        String exec = s.exec().accessToken();
        long id = api.post("/api/v1/quotations", exec, request(s.customer(), machineLine(s.machine(), "1"))).data().path("id").asLong();
        // without required approval, an executive still lacks ISSUE_QUOTATIONS; the manager issues
        assertThat(api.post("/api/v1/quotations/" + id + "/issue", exec, null).status()).isEqualTo(403);
        var v1 = api.post("/api/v1/quotations/" + id + "/issue", s.manager().accessToken(), null);
        assertThat(status(v1)).isEqualTo("ISSUED");

        var revised = api.post("/api/v1/quotations/" + id + "/revise", exec, Map.of("comment", "Customer asked for 2 units"));
        assertThat(status(revised)).isEqualTo("DRAFT");
        assertThat(revised.data().path("currentVersionNo").asInt()).isEqualTo(2);
        assertThat(revised.data().path("quotationNumber").asText()).isEqualTo(v1.data().path("quotationNumber").asText());
        assertThat(revised.data().path("current").path("items").size()).isEqualTo(1);

        Map<String, Object> edit = request(s.customer(), machineLine(s.machine(), "2"));
        edit.put("version", revised.data().path("version").asLong());
        var edited = api.put("/api/v1/quotations/" + id, exec, edit);
        assertThat(edited.status()).isEqualTo(200);
        assertThat(edited.data().path("grandTotal").decimalValue()).isEqualByComparingTo("236000.00");

        JsonNode old = api.get("/api/v1/quotations/" + id + "/versions/1", exec).data();
        assertThat(old.path("locked").asBoolean()).isTrue();
        assertThat(old.path("totals").path("grandTotal").decimalValue()).isEqualByComparingTo("118000.00");
        assertThat(edited.data().path("versions").size()).isEqualTo(2);

        // entity-level guard: even direct persistence code cannot change an issued version
        assertThatThrownBy(() -> tx.executeWithoutResult(st -> {
            QuotationVersion locked = versionRepository.findByQuotationIdAndVersionNo(id, 1).orElseThrow();
            locked.setSubject("tampered");
            versionRepository.flush();
        })).hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void expiryAndCancellation() throws Exception {
        Setup s = setup("Expiry Co", false);
        String m = s.manager().accessToken();
        long id = api.post("/api/v1/quotations", m, request(s.customer(), machineLine(s.machine(), "1"))).data().path("id").asLong();
        api.post("/api/v1/quotations/" + id + "/issue", m, null);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        workflowService.expireOverdue(today);
        assertThat(status(api.get("/api/v1/quotations/" + id, m))).isEqualTo("ISSUED");
        workflowService.expireOverdue(today.plusDays(31));
        assertThat(status(api.get("/api/v1/quotations/" + id, m))).isEqualTo("EXPIRED");
        // expired quotations can be revised into a fresh draft
        assertThat(status(api.post("/api/v1/quotations/" + id + "/revise", m, null))).isEqualTo("DRAFT");

        var cancelled = api.post("/api/v1/quotations/" + id + "/cancel", m, Map.of("reason", "Customer postponed purchase"));
        assertThat(status(cancelled)).isEqualTo("CANCELLED");
        assertThat(api.post("/api/v1/quotations/" + id + "/cancel", m, Map.of("reason", "again")).status()).isEqualTo(409);
        assertThat(api.post("/api/v1/quotations/" + id + "/cancel", m, Map.of()).status()).isEqualTo(400);
    }
}
