package cn.kennylee.banyan.samples.excel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 按列号无表头导出接口样例。
 *
 * @author kennylee
 * @since 0.1.0
 */
class RawExportSampleTest extends AbstractExcelSampleTest {

    @Test
    @DisplayName("GET /export/raw 无表头按列号写出")
    void exportsRawWithoutHeader() throws Exception {
        // when
        byte[] body = mockMvc.perform(get("/export/raw").param("rows", "3"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", containsString("orders-raw.xlsx")))
            .andReturn().getResponse().getContentAsByteArray();

        // then
        File file = writeTemp(".xlsx", body);
        assertEquals(3, ExcelTestSupport.physicalRowCount(file), "无表头时 3 行数据即 3 行物理行");
        assertEquals("ORD-00001", ExcelTestSupport.cellString(file, 0, 0));
        assertEquals("客户0", ExcelTestSupport.cellString(file, 0, 1));
        assertEquals(100.0d, Double.parseDouble(ExcelTestSupport.cellString(file, 0, 2)));
        assertEquals("PAID", ExcelTestSupport.cellString(file, 0, 3));
    }

    @Test
    @DisplayName("GET /export/raw-skip 跳过前置行，数据从第 N+1 行开始")
    void exportsRawWithSkip() throws Exception {
        // when
        byte[] body = mockMvc.perform(get("/export/raw-skip")
                .param("rows", "2")
                .param("skipRows", "1"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsByteArray();

        // then
        File file = writeTemp(".xlsx", body);
        assertNull(ExcelTestSupport.cellString(file, 0, 0), "首行应留空");
        assertEquals("ORD-00001", ExcelTestSupport.cellString(file, 1, 0), "数据应从第 2 行开始");
    }
}
