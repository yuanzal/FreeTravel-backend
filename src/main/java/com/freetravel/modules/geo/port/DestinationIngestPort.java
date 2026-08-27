package com.freetravel.modules.geo.port;

/**
 * 爬虫/批量导入接入点（M8-F7 空实现，阶段 2b 替换）。
 */
public interface DestinationIngestPort {

    /**
     * @param raw 原始文本或结构化 JSON，由适配器解析
     * @return 写入或更新的 destinationId
     */
    String ingest(String raw);
}
