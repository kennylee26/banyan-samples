package cn.kennylee.banyan.samples.remote.api;

import jakarta.validation.constraints.NotBlank;

/**
 * 回显请求。
 *
 * @param message 消息
 * @author kennylee
 * @since 0.1.0
 */
public record EchoReq(@NotBlank String message) {
}
