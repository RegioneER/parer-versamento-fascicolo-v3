/*
 * Engineering Ingegneria Informatica S.p.A.
 *
 * Copyright (C) 2023 Regione Emilia-Romagna <p/> This program is free software: you can
 * redistribute it and/or modify it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the License, or (at your option)
 * any later version. <p/> This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
 * PARTICULAR PURPOSE. See the GNU Affero General Public License for more details. <p/> You should
 * have received a copy of the GNU Affero General Public License along with this program. If not,
 * see <https://www.gnu.org/licenses/>.
 */

package it.eng.parer.fascicolo.beans.cache;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.arc.InactiveBeanException;
import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.redis.datasource.value.ValueCommands;
import jakarta.enterprise.inject.Instance;

/**
 * Verifica il comportamento fail-open di {@link CacheHelper}: Redis non disponibile o cache
 * disabilitata non devono mai propagare errori al chiamante, che ricade sulla lettura da DB.
 */
@SuppressWarnings("unchecked")
class RedisCacheHelperFallbackTest {

    private Instance<RedisDataSource> dataSourceInstance;
    private ValueCommands<String, String> valueCommands;

    @BeforeEach
    void setUp() {
        RedisDataSource dataSource = mock(RedisDataSource.class);
        valueCommands = mock(ValueCommands.class);
        when(dataSource.value(String.class))
                .thenReturn((ValueCommands<String, String>) valueCommands);
        dataSourceInstance = mock(Instance.class);
        when(dataSourceInstance.get()).thenReturn(dataSource);
    }

    private CacheHelper helper(boolean enabled) {
        return new CacheHelper(dataSourceInstance, enabled, "ns", Duration.ofMinutes(1),
                Duration.ofMinutes(1), Duration.ofMinutes(1));
    }

    @Test
    void redisDown_readReturnsNull_writeIgnored() {
        when(valueCommands.get(anyString())).thenThrow(new RuntimeException("Redis down"));
        doThrow(new RuntimeException("Redis down")).when(valueCommands)
                .setex(anyString(), anyLong(), anyString());
        CacheHelper helper = helper(true);

        assertNull(helper.getParamApplic("k"));
        assertNull(helper.getBackendValue("k"));
        assertNull(helper.getDecErroreId("k"));
        assertDoesNotThrow(() -> helper.putParamApplic("k", "v"));
        assertDoesNotThrow(() -> helper.putBackendValue("k", "v"));
        assertDoesNotThrow(() -> helper.putDecErroreId("k", 1L));
    }

    @Test
    void inactiveRedisClient_cacheDisabledWithoutErrors() {
        when(dataSourceInstance.get()).thenThrow(new InactiveBeanException("Redis non attivo"));
        CacheHelper helper = helper(true);

        assertNull(helper.getParamApplic("k"));
        assertDoesNotThrow(() -> helper.putParamApplic("k", "v"));
    }

    @Test
    void invalidIdInCache_returnsNull() {
        when(valueCommands.get("ns:k")).thenReturn("non-un-numero");

        assertNull(helper(true).getDecErroreId("k"));
    }

    @Test
    void hit_usesNamespacedKey() {
        when(valueCommands.get("ns:k")).thenReturn("42");

        assertEquals(42L, helper(true).getDecErroreId("k"));
    }

    @Test
    void put_setsTtlOnNamespacedKey() {
        helper(true).putParamApplic("k", "v");

        verify(valueCommands).setex("ns:k", 60L, "v");
    }

    @Test
    void disabled_neverTouchesRedis() {
        CacheHelper helper = helper(false);

        assertNull(helper.getParamApplic("k"));
        helper.putParamApplic("k", "v");

        verifyNoInteractions(dataSourceInstance);
        verify(valueCommands, never()).setex(anyString(), anyLong(), anyString());
    }
}
