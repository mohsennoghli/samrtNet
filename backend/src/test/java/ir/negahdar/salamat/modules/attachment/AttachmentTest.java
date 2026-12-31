package ir.negahdar.salamat.modules.attachment;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * عکس و سند دستگاه و دستور کار: آپلود با نوع سند و توضیح، فهرست،
 * پیش‌نمایش عکس، دانلود سند، حذف فقط برای نقش مجاز و خطاهای فارسی
 * نوع/حجم نامجاز. دستگاه ۱ و دستور کار ۱ از داده نمونه‌اند.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AttachmentTest {

    @Autowired
    private MockMvc mockMvc;

    private String login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new ObjectMapper().readTree(body).path("token").asText();
    }

    private static byte[] pngBytes() {
        byte[] head = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        byte[] bytes = new byte[64];
        System.arraycopy(head, 0, bytes, 0, head.length);
        return bytes;
    }

    private static byte[] pdfBytes() {
        return "%PDF-1.4\n% demo\n".getBytes(StandardCharsets.US_ASCII);
    }

    private MockMultipartHttpServletRequestBuilder upload(String ownerType, long ownerId,
                                                          String docType, MockMultipartFile file) {
        return multipart("/api/attachments")
                .file(file)
                .param("ownerType", ownerType)
                .param("ownerId", String.valueOf(ownerId))
                .param("docType", docType)
                .param("description", "توضیح آزمایشی سند");
    }

    @Test
    void supervisorUploadsEquipmentPhotoPreviewsDownloadsAndDeletes() throws Exception {
        String token = login("ali.rezaei"); // سرپرست نت
        String body = mockMvc.perform(upload("EQUIPMENT", 1, "EQUIPMENT_PHOTO",
                        new MockMultipartFile("file", "عکس دستگاه.png", "image/png", pngBytes()))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.docType").value("EQUIPMENT_PHOTO"))
                .andExpect(jsonPath("$.image").value(true))
                .andExpect(jsonPath("$.description").value("توضیح آزمایشی سند"))
                .andExpect(jsonPath("$.canDelete").value(true))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = new ObjectMapper().readTree(body).path("id").asLong();

        mockMvc.perform(get("/api/attachments?ownerType=EQUIPMENT&ownerId=1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canUpload").value(true))
                .andExpect(jsonPath("$.canDelete").value(true))
                .andExpect(jsonPath("$.items[0].id").value(id));

        mockMvc.perform(get("/api/attachments/" + id + "/preview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("Content-Disposition", containsString("inline")));

        mockMvc.perform(get("/api/attachments/" + id + "/download")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")));

        mockMvc.perform(delete("/api/attachments/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/attachments/" + id + "/download")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("پیدا نشد")));
    }

    @Test
    void technicianUploadsWorkOrderDocumentButCannotDelete() throws Exception {
        String technician = login("mohammad.karimi"); // تکنسین
        String body = mockMvc.perform(upload("WORK_ORDER", 1, "SERVICE_REPORT",
                        new MockMultipartFile("file", "گزارش سرویس.pdf", "application/pdf", pdfBytes()))
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.image").value(false))
                .andExpect(jsonPath("$.canDelete").value(false))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = new ObjectMapper().readTree(body).path("id").asLong();

        mockMvc.perform(delete("/api/attachments/" + id)
                        .header("Authorization", "Bearer " + technician))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("فقط برای مدیر سیستم و سرپرست نت")));

        String supervisor = login("ali.rezaei");
        mockMvc.perform(delete("/api/attachments/" + id)
                        .header("Authorization", "Bearer " + supervisor))
                .andExpect(status().isNoContent());
    }

    @Test
    void requesterCannotUpload() throws Exception {
        String requester = login("maryam.hosseini"); // درخواست‌کننده
        mockMvc.perform(upload("EQUIPMENT", 1, "EQUIPMENT_PHOTO",
                        new MockMultipartFile("file", "photo.png", "image/png", pngBytes()))
                        .header("Authorization", "Bearer " + requester))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("اجازه آپلود")));
    }

    @Test
    void disallowedTypeAndFakeImageAndOversizeGetPersianErrors() throws Exception {
        String token = login("ali.rezaei");

        mockMvc.perform(upload("EQUIPMENT", 1, "OTHER",
                        new MockMultipartFile("file", "virus.exe", "application/octet-stream",
                                new byte[]{0x4D, 0x5A, 1, 2}))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("مجاز نیست")));

        // فایل اجرایی با پسوند جعلی jpg: امضای فایل نمی‌خواند
        mockMvc.perform(upload("EQUIPMENT", 1, "EQUIPMENT_PHOTO",
                        new MockMultipartFile("file", "photo.jpg", "image/jpeg",
                                new byte[]{0x4D, 0x5A, (byte) 0x90, 0x00}))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("هم‌خوان نیست")));

        byte[] big = new byte[10 * 1024 * 1024 + 1];
        big[0] = (byte) 0xFF;
        big[1] = (byte) 0xD8;
        big[2] = (byte) 0xFF;
        mockMvc.perform(upload("EQUIPMENT", 1, "EQUIPMENT_PHOTO",
                        new MockMultipartFile("file", "big.jpg", "image/jpeg", big))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("سقف مجاز")));
    }

    @Test
    void unknownOwnerAndMissingLogin() throws Exception {
        String token = login("ali.rezaei");
        mockMvc.perform(get("/api/attachments?ownerType=EQUIPMENT&ownerId=999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("دستگاه پیدا نشد")));

        mockMvc.perform(get("/api/attachments?ownerType=WORK_ORDER&ownerId=999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("دستور کار پیدا نشد")));

        mockMvc.perform(get("/api/attachments?ownerType=EQUIPMENT&ownerId=1"))
                .andExpect(status().isUnauthorized());
    }
}
