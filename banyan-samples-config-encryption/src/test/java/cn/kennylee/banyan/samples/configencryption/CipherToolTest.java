package cn.kennylee.banyan.samples.configencryption;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 密文生成器：用真实子进程跑，验证明文从标准输入读、密钥从环境变量读、命令行不传两者。
 *
 * <p>生成器的入口是 {@code CipherTool.main}，读真实的 stdin 与环境变量，
 * 在同进程里用反射调它测不到「密钥不经命令行」这条——子进程才是真实场景。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
class CipherToolTest {

    /** 入口类的全限定名。 */
    private static final String TOOL_CLASS =
            "cn.kennylee.banyan.spring.configencryption.CipherTool";

    /** 密钥环境变量名。 */
    private static final String PASSWORD_ENV = "BANYAN_ENCRYPT_PASSWORD";

    /** 进程超时。 */
    private static final long TIMEOUT_SECONDS = 60;

    /** 用真实子进程跑一次生成器。 */
    @Test
    void encryptsPlaintextFromStdin() throws Exception {
        // given
        Process process = start(List.of(), "from-stdin-value");

        // when
        Result result = await(process);

        // then
        assertEquals(0, result.exitCode(), "应正常退出，错误输出：" + result.err());
        String ciphertext = result.out().trim();
        assertTrue(ciphertext.startsWith("BE(aes-gcm:"), "应产出完整信封，实际：" + ciphertext);
        assertTrue(ciphertext.endsWith(")"));
    }

    /** 生成的密文能被应用解出明文。 */
    @Test
    void generatedCiphertextIsDecryptable() throws Exception {
        // given
        Result result = await(start(List.of(), "round-trip-value"));

        // when
        String decrypted = decrypt(result.out().trim());

        // then
        assertEquals("round-trip-value", decrypted);
    }

    /** genkey 输出随机密钥，每次不同。 */
    @Test
    void genkeyOutputsRandomKey() throws Exception {
        // when
        String first = await(start(List.of("genkey"), "")).out().trim();
        String second = await(start(List.of("genkey"), "")).out().trim();

        // then
        assertFalse(first.isEmpty());
        assertNotEquals(first, second, "两次生成的密钥应不同");
        assertTrue(first.length() >= 32, "密钥长度应足够，实际 " + first.length());
    }

    /** 缺少密钥时失败，不产出密文。 */
    @Test
    void failsWithoutKey() throws Exception {
        // given
        Process process = start(List.of(), "no-key-value", false);

        // when
        Result result = await(process);

        // then
        assertNotEquals(0, result.exitCode(), "缺密钥应失败");
        assertTrue(result.err().contains(PASSWORD_ENV) || result.out().contains(PASSWORD_ENV),
                "错误信息应指明密钥来源，实际输出：" + result.out() + result.err());
    }

    /** 命令行里出现密钥参数时被拒绝。 */
    @Test
    void rejectsKeyAsCommandLineArgument() throws Exception {
        // given
        Process process = start(List.of("--password", SampleKeys.CURRENT), "x");

        // when
        Result result = await(process);

        // then
        assertNotEquals(0, result.exitCode(), "命令行密钥应被拒绝");
        assertFalse(result.out().contains("BE("), "被拒绝时不应产出密文");
    }

    /** 命令行里出现明文参数时被拒绝。 */
    @Test
    void rejectsPlaintextAsCommandLineArgument() throws Exception {
        // given
        Process process = start(List.of("my-secret-plaintext"), "x");

        // when
        Result result = await(process);

        // then
        assertNotEquals(0, result.exitCode(), "命令行明文应被拒绝");
        assertFalse(result.out().contains("BE("), "被拒绝时不应产出密文");
    }

    /** 输出里不出现密钥。 */
    @Test
    void outputOmitsKey() throws Exception {
        // when
        Result result = await(start(List.of(), "output-check"));

        // then
        assertFalse(result.out().contains(SampleKeys.CURRENT), "输出不应包含密钥");
        assertFalse(result.err().contains(SampleKeys.CURRENT), "错误输出不应包含密钥");
    }

    /** 用运行时解密路径解出明文。 */
    private static String decrypt(String ciphertext) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(javaCommand(), "-cp", classpath(),
                DecryptProbe.class.getName(), ciphertext);
        builder.environment().put(PASSWORD_ENV, SampleKeys.CURRENT);
        Process process = builder.start();
        Result result = await(process);
        assertEquals(0, result.exitCode(), "解密探针应正常退出，错误输出：" + result.err());
        return result.out().trim();
    }

    /** 启动一个生成器子进程。 */
    private static Process start(List<String> args, String stdin) throws IOException {
        return start(args, stdin, true);
    }

    /** 启动一个生成器子进程，可指定是否注入密钥。 */
    private static Process start(List<String> args, String stdin, boolean withKey) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(javaCommand());
        command.add("-cp");
        command.add(classpath());
        command.add(TOOL_CLASS);
        command.addAll(args);
        ProcessBuilder builder = new ProcessBuilder(command);
        if (withKey) {
            builder.environment().put(PASSWORD_ENV, SampleKeys.CURRENT);
        } else {
            builder.environment().remove(PASSWORD_ENV);
        }
        Process process = builder.start();
        try (PrintStream out = new PrintStream(process.getOutputStream(), true, StandardCharsets.UTF_8)) {
            out.print(stdin);
        }
        return process;
    }

    /** 等待进程结束并收集输出。 */
    private static Result await(Process process) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        Thread outReader = reader(process.getInputStream(), out);
        Thread errReader = reader(process.getErrorStream(), err);
        boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            throw new IllegalStateException("生成器进程超时");
        }
        outReader.join(5000);
        errReader.join(5000);
        return new Result(process.exitValue(),
                out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    /** 起一个线程把输入流读进输出流。 */
    private static Thread reader(InputStream in, ByteArrayOutputStream target) {
        Thread thread = new Thread(() -> {
            try (InputStream stream = in) {
                stream.transferTo(target);
            } catch (IOException e) {
                // 进程结束时流关闭属正常
            }
        });
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    /** 当前 JVM 的 java 可执行文件。 */
    private static String javaCommand() {
        return Path.of(System.getProperty("java.home"), "bin", "java").toString();
    }

    /** 子进程用的 classpath：当前测试 classpath 加上测试类目录。 */
    private static String classpath() {
        return System.getProperty("java.class.path");
    }

    /** 一次子进程运行的退出码与输出。 */
    private record Result(int exitCode, String out, String err) {
    }
}
