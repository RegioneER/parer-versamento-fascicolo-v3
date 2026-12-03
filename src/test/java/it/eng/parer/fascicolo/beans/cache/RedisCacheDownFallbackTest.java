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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import org.hibernate.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.test.InjectMock;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.h2.H2DatabaseTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import it.eng.parer.DatabaseInit;
import it.eng.parer.Profiles;
import it.eng.parer.fascicolo.beans.IConfigurationDao;
import it.eng.parer.fascicolo.beans.utils.messages.MessaggiWSHelper;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

/**
 * Cache non utilizzabile (Redis down: letture null, scritture ignorate): i servizi devono
 * continuare a funzionare leggendo sempre dal DB.
 */
@QuarkusTest
@QuarkusTestResource(H2DatabaseTestResource.class)
@TestProfile(Profiles.Redis.class)
class RedisCacheDownFallbackTest {

    @InjectMock
    CacheHelper cacheHelper;

    @Inject
    EntityManager entityManager;

    @Inject
    DatabaseInit databaseInit;

    @Inject
    IConfigurationDao configurationDao;

    @Inject
    MessaggiWSHelper messaggiWSHelper;

    @BeforeEach
    void redisDown() {
        // Mockito restituirebbe 0L per il Long: si simula esplicitamente il miss/errore
        when(cacheHelper.getDecErroreId(anyString())).thenReturn(null);
    }

    private long queryCount() {
        return entityManager.unwrap(Session.class).getSessionFactory().getStatistics()
                .getQueryExecutionCount();
    }

    @Test
    @TestTransaction
    void paramApplic_fallsBackToDb() {
        databaseInit.insertParametroApplicazione("NM_REDIS_DOWN", "VALORE");

        long before = queryCount();
        assertEquals("VALORE", configurationDao.getParamApplicValue("NM_REDIS_DOWN"));
        long afterFirst = queryCount();
        assertEquals("VALORE", configurationDao.getParamApplicValue("NM_REDIS_DOWN"));

        assertTrue(afterFirst > before);
        assertTrue(queryCount() > afterFirst);
    }

    @Test
    @TestTransaction
    void decErrore_fallsBackToDb() {
        databaseInit.initErrors("REDIS-DOWN-001");

        long before = queryCount();
        Long id = messaggiWSHelper.caricaDecErrore("REDIS-DOWN-001").getIdErrSacer();
        long afterFirst = queryCount();

        assertEquals(id, messaggiWSHelper.caricaDecErrore("REDIS-DOWN-001").getIdErrSacer());
        assertTrue(afterFirst > before);
        assertTrue(queryCount() > afterFirst);
    }
}
