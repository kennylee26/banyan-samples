package cn.kennylee.banyan.samples.excel.parser;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 无表头按列号读取的上传接口样例。
 *
 * @author kennylee
 * @since 0.1.0
 */
class RawParseSampleTest extends AbstractParseSampleTest {

    @Test
    @DisplayName("POST /parse/raw 无表头按列号读取并转具体类型")
    void parsesRawByColumn() throws Exception {
        // given
        MockMultipartFile file = rawXlsxFile(rawRows(3));

        // when
        ResultActions actions = mockMvc.perform(multipart("/parse/raw").file(file));

        // then
        actions.andExpect(status().isOk())
            .andExpect(jsonPath("$.totalRows").value(3))
            .andExpect(jsonPath("$.rows[0].orderNo").value("ORD-1"))
            .andExpect(jsonPath("$.rows[0].mobile").value("13800000001"))
            .andExpect(jsonPath("$.rows[0].amount").value(10.5));
    }

    @Test
    @DisplayName("POST /parse/raw 跳过整行空的行")
    void skipsEmptyRows() throws Exception {
        // given
        MockMultipartFile file = rawXlsxWithEmptyRows();

        // when
        ResultActions actions = mockMvc.perform(multipart("/parse/raw").file(file));

        // then
        actions.andExpect(status().isOk())
            .andExpect(jsonPath("$.totalRows").value(2))
            .andExpect(jsonPath("$.rows.length()").value(2))
            .andExpect(jsonPath("$.rows[1].orderNo").value("ORD-2"));
    }

    @Test
    @DisplayName("POST /parse/raw-limit 限制行数并截断")
    void limitsRawRows() throws Exception {
        // given
        MockMultipartFile file = rawXlsxFile(rawRows(5));

        // when
        ResultActions actions = mockMvc.perform(multipart("/parse/raw-limit")
            .file(file)
            .param("maxRows", "2"));

        // then
        actions.andExpect(status().isOk())
            .andExpect(jsonPath("$.totalRows").value(2))
            .andExpect(jsonPath("$.truncated").value(true))
            .andExpect(jsonPath("$.rows.length()").value(2));
    }
}
