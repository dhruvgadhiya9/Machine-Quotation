package com.textilequote.quotation;

import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import com.textilequote.common.util.Hashing;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static com.textilequote.quotation.QuotationFixtures.machineLine;
import static com.textilequote.quotation.QuotationFixtures.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class QuotationPdfIT extends AbstractIntegrationTest {

    QuotationFixtures fx;

    @BeforeEach
    void setUp() {
        fx = new QuotationFixtures(api);
    }

    MvcResult fetch(String url, String token) throws Exception {
        return api.raw(get(url), token);
    }

    static String text(byte[] pdf) throws Exception {
        try (var doc = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    @Test
    void embeddedFontHasTheRupeeSign() throws Exception {
        try (var in = new ClassPathResource("fonts/NotoSans-Regular.ttf").getInputStream()) {
            var font = new TTFParser().parse(new RandomAccessReadBuffer(in));
            assertThat(font.getUnicodeCmapLookup().getGlyphId(0x20B9)).isPositive();
        }
    }

    @Test
    void issuedPdfIsStoredOnceAndServedUnchanged() throws Exception {
        TestApi.Session owner = api.registerCompany("Pdf Co");
        String t = owner.accessToken();
        long customer = fx.customer(t, "Pdf Customer", "24", "IN").path("id").asLong();
        long machine = fx.machine(t, "Pdf Circular Knitting Machine", "2500000", "18", "TAX_EXCLUSIVE").path("id").asLong();
        long id = api.post("/api/v1/quotations", t, request(customer, machineLine(machine, "1"))).data().path("id").asLong();

        // draft preview: watermarked, not stored, no issued download yet
        MvcResult preview = fetch("/api/v1/quotations/" + id + "/preview", t);
        assertThat(preview.getResponse().getStatus()).isEqualTo(200);
        assertThat(preview.getResponse().getContentType()).isEqualTo("application/pdf");
        assertThat(text(preview.getResponse().getContentAsByteArray())).contains("DRAFT");
        assertThat(fetch("/api/v1/quotations/" + id + "/pdf", t).getResponse().getStatus()).isEqualTo(409);
        assertThat(api.get("/api/v1/quotations/" + id + "/documents", t).data().size()).isZero();

        var issued = api.post("/api/v1/quotations/" + id + "/issue", t, null);
        assertThat(issued.status()).isEqualTo(200);
        String number = issued.data().path("quotationNumber").asText();
        var docs = api.get("/api/v1/quotations/" + id + "/documents", t).data();
        assertThat(docs.size()).isEqualTo(1);
        String sha = docs.get(0).path("sha256").asText();

        MvcResult first = fetch("/api/v1/quotations/" + id + "/pdf", t);
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        byte[] pdf = first.getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        assertThat(Hashing.sha256Hex(pdf)).isEqualTo(sha);
        assertThat(first.getResponse().getHeader("Content-Disposition")).contains("attachment").contains(number + "-V1.pdf");
        String content = text(pdf);
        assertThat(content).contains(number).contains("Pdf Circular Knitting Machine").contains("Pdf Customer")
                .contains("₹29,50,000.00").contains("Rupees Twenty Nine Lakh Fifty Thousand Only").doesNotContain("DRAFT");

        // served from storage: byte-identical on every download, also through the preview endpoint
        assertThat(fetch("/api/v1/quotations/" + id + "/pdf?version=1", t).getResponse().getContentAsByteArray()).isEqualTo(pdf);
        assertThat(fetch("/api/v1/quotations/" + id + "/preview", t).getResponse().getContentAsByteArray()).isEqualTo(pdf);

        // other companies cannot reach it
        TestApi.Session other = api.registerCompany("Other Pdf Co");
        assertThat(fetch("/api/v1/quotations/" + id + "/pdf", other.accessToken()).getResponse().getStatus()).isEqualTo(404);
        // and nobody without a token
        assertThat(fetch("/api/v1/quotations/" + id + "/pdf", null).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void shareLinksAreTimeLimitedRevocableAndMarkViewed() throws Exception {
        TestApi.Session owner = api.registerCompany("Share Co");
        String t = owner.accessToken();
        long customer = fx.customer(t, "Share Customer", "27", "IN").path("id").asLong();
        long machine = fx.machine(t, "Share Machine", "100000", "18", "TAX_EXCLUSIVE").path("id").asLong();
        long id = api.post("/api/v1/quotations", t, request(customer, machineLine(machine, "1"))).data().path("id").asLong();
        assertThat(api.post("/api/v1/quotations/" + id + "/share", t, Map.of()).status()).isEqualTo(409);
        api.post("/api/v1/quotations/" + id + "/issue", t, null);
        api.post("/api/v1/quotations/" + id + "/status", t, Map.of("status", "SENT"));

        assertThat(api.post("/api/v1/quotations/" + id + "/share", t, Map.of("days", 90)).status()).isEqualTo(400);
        var share = api.post("/api/v1/quotations/" + id + "/share", t, Map.of("days", 3));
        assertThat(share.status()).isEqualTo(200);
        String url = share.data().path("url").asText();
        String path = url.substring(url.indexOf("/api/v1/"));

        MvcResult opened = fetch(path, null);
        assertThat(opened.getResponse().getStatus()).isEqualTo(200);
        assertThat(opened.getResponse().getHeader("Content-Disposition")).contains("inline");
        assertThat(api.get("/api/v1/quotations/" + id, t).data().path("status").asText()).isEqualTo("VIEWED");
        assertThat(fetch(path.substring(0, path.length() - 4) + "abcd", null).getResponse().getStatus()).isEqualTo(404);

        // a new link replaces the old one; revoking disables all
        String second = api.post("/api/v1/quotations/" + id + "/share", t, null).data().path("url").asText();
        assertThat(fetch(path, null).getResponse().getStatus()).isEqualTo(404);
        String secondPath = second.substring(second.indexOf("/api/v1/"));
        assertThat(fetch(secondPath, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(api.delete("/api/v1/quotations/" + id + "/share", t).status()).isEqualTo(200);
        assertThat(fetch(secondPath, null).getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void technicalAndExportTemplatesRender() throws Exception {
        TestApi.Session owner = api.registerCompany("Template Co");
        String t = owner.accessToken();
        long customer = fx.customer(t, "Dhaka Mills", "", "BD").path("id").asLong();
        long machine = fx.machine(t, "Export Rapier Loom", "500000", "18", "TAX_EXCLUSIVE").path("id").asLong();

        Map<String, Object> tech = request(customer, machineLine(machine, "2"));
        tech.put("templateCode", QuotationTemplate.DETAILED);
        long techId = api.post("/api/v1/quotations", t, tech).data().path("id").asLong();
        String techText = text(fetch("/api/v1/quotations/" + techId + "/preview", t).getResponse().getContentAsByteArray());
        assertThat(techText).contains("TECHNO-COMMERCIAL").contains("TECHNICAL SPECIFICATIONS").contains("Diameter");

        Map<String, Object> export = request(customer, machineLine(machine, "1"));
        export.put("templateCode", QuotationTemplate.EXPORT);
        export.put("supplyType", "EXPORT_WITHOUT_PAYMENT");
        var created = api.post("/api/v1/quotations", t, export);
        assertThat(created.status()).isEqualTo(201);
        long exportId = created.data().path("id").asLong();
        api.post("/api/v1/quotations/" + exportId + "/issue", t, null);
        String exportText = text(fetch("/api/v1/quotations/" + exportId + "/pdf", t).getResponse().getContentAsByteArray());
        assertThat(exportText).contains("EXPORT QUOTATION").contains("Letter of Undertaking").contains("₹5,00,000.00");
    }
}
