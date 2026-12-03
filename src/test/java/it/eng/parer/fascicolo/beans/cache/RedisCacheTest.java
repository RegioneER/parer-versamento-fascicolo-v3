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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.hibernate.Session;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.h2.H2DatabaseTestResource;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import it.eng.parer.DatabaseInit;
import it.eng.parer.Profiles;
import it.eng.parer.fascicolo.beans.IConfigurationDao;
import it.eng.parer.fascicolo.beans.ISalvataggioBackendDao;
import it.eng.parer.fascicolo.beans.dto.BackendStorage;
import it.eng.parer.fascicolo.beans.utils.messages.MessaggiWSHelper;
import it.eng.parer.fascicolo.jpa.entity.DecBackend;
import it.eng.parer.fascicolo.jpa.entity.DecErrSacer;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import jakarta.persistence.EntityManager;

@QuarkusTest
@QuarkusTestResource(H2DatabaseTestResource.class)
@TestProfile(Profiles.Redis.class)
class RedisCacheTest {

    @ConfigProperty(name = "parer.fascicolo.cache.namespace")
    String namespace;

    @Inject
    RedisDataSource redis;

    @Inject
    EntityManager entityManager;

    @Inject
    DatabaseInit databaseInit;

    @Inject
    IConfigurationDao configurationDao;

    @Inject
    MessaggiWSHelper messaggiWSHelper;

    @Inject
    ISalvataggioBackendDao backendDao;

    @BeforeEach
    void cleanCache() {
        List<String> keys = redis.key().keys(namespace + ":*");
        if (!keys.isEmpty()) {
            redis.key().del(keys.toArray(new String[0]));
        }
    }

    private long queryCount() {
        Statistics stats = entityManager.unwrap(Session.class).getSessionFactory().getStatistics();
        return stats.getQueryExecutionCount();
    }

    @Test
    @TestTransaction
    void paramApplic_secondReadFromRedis() {
        databaseInit.insertParametroApplicazione("NM_REDIS_TEST", "VALORE");

        long before = queryCount();
        assertEquals("VALORE", configurationDao.getParamApplicValue("NM_REDIS_TEST"));
        long afterFirst = queryCount();
        assertTrue(afterFirst > before);

        assertEquals("VALORE", configurationDao.getParamApplicValue("NM_REDIS_TEST"));
        assertEquals(afterFirst, queryCount());
        assertEquals(1, redis.key().keys(namespace + ":param|NM_REDIS_TEST|*").size());
    }

    @Test
    @TestTransaction
    void decErrore_secondReadFromRedis() {
        databaseInit.initErrors("REDIS-001");

        DecErrSacer first = messaggiWSHelper.caricaDecErrore("REDIS-001");
        long afterFirst = queryCount();

        DecErrSacer second = messaggiWSHelper.caricaDecErrore("REDIS-001");
        assertEquals(afterFirst, queryCount());
        assertEquals(first.getIdErrSacer(), second.getIdErrSacer());
        assertNotNull(redis.value(String.class).get(namespace + ":decerrore|REDIS-001"));
    }

    @Test
    @TestTransaction
    void backend_secondReadFromRedis() throws Exception {
        DecBackend backend = new DecBackend();
        backend.setNmBackend("OS_REDIS_TEST");
        backend.setNmTipoBackend("OS");
        backend.setDlBackendUri("http://localhost:9000");
        entityManager.persist(backend);

        BackendStorage first = backendDao.getBackend("OS_REDIS_TEST");
        long afterFirst = queryCount();

        BackendStorage second = backendDao.getBackend("OS_REDIS_TEST");
        assertEquals(afterFirst, queryCount());
        assertEquals(first.getType(), second.getType());
        assertEquals("OS_REDIS_TEST", second.getBackendName());
    }
}
