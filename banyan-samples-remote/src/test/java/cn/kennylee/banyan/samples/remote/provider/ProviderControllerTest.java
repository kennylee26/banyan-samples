package cn.kennylee.banyan.samples.remote.provider;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 服务端：不写 controller，接口自动成为 HTTP 入口。
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootTest(classes = ProviderApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = "spring.profiles.active=server")
@AutoConfigureMockMvc
class ProviderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    /**
     * 映射生效并调用到实现 bean。
     *
     * @throws Exception 请求失败
     */
    @Test
    void routesToImplementation() throws Exception {
        mockMvc.perform(post("/remote/echo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("impl:hello"));
    }

    /**
     * 接口上的校验注解生效：空消息 400，正常消息 200。
     *
     * @throws Exception 请求失败
     */
    @Test
    void validatesRequestBody() throws Exception {
        mockMvc.perform(post("/remote/validated")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/remote/validated")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok:hello"));
    }
}
