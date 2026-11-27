package com.example.managementplatform.bean;

/**
 * 通用接口响应。
 *
 * @param code 业务响应码
 * @param message 响应说明
 * @param data 响应数据
 * @param <T> 响应数据类型
 */
public record BaseResp<T>(int code, String message, T data) {

    /**
     * 构建成功响应。
     *
     * @param data 响应数据
     * @param <T> 响应数据类型
     * @return 业务响应码为 200 的响应
     */
    public static <T> BaseResp<T> success(T data) {
        return new BaseResp<>(200, "success", data);
    }

    /**
     * 构建失败响应。
     *
     * @param code 业务响应码
     * @param message 失败说明
     * @param <T> 响应数据类型
     * @return 不含数据的失败响应
     */
    public static <T> BaseResp<T> fail(int code, String message) {
        return new BaseResp<>(code, message, null);
    }
}
