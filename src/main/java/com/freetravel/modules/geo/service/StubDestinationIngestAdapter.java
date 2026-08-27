package com.freetravel.modules.geo.service;

import org.springframework.stereotype.Service;

import com.freetravel.modules.geo.port.DestinationIngestPort;

/** M8-F7：爬虫 Port 占位，管理端 TODO */
@Service
public class StubDestinationIngestAdapter implements DestinationIngestPort {

    @Override
    public String ingest(String raw) {
        throw new UnsupportedOperationException("DestinationIngestPort 尚未接入，请使用 SEED/MANUAL 数据");
    }
}
