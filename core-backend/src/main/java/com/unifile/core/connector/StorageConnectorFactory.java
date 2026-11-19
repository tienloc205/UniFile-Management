package com.unifile.core.connector;

import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.exception.UnifileException;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class StorageConnectorFactory {

    private final Map<String, StorageConnector> connectorMap;

    public StorageConnectorFactory(Map<String, StorageConnector> connectorMap) {
        this.connectorMap = connectorMap;
    }

    public StorageConnector getConnector(ProviderType providerType) {
        StorageConnector connector = connectorMap.get(providerType.name());
        if (connector == null) {
            throw UnifileException.unsupportedOperation("Chưa hỗ trợ Storage Connector cho loại: " + providerType);
        }
        return connector;
    }
}
