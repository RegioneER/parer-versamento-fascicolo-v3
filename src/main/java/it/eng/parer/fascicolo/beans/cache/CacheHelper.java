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

import java.time.Duration;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micrometer.core.instrument.Metrics;
import io.quarkus.arc.InactiveBeanException;
import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.redis.datasource.value.ValueCommands;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

/**
 * Helper per la cache distribuita (Redis) condivisa tra le repliche del servizio. Nessuna cache
 * locale; la retention e' basata solo sul TTL (SETEX). In caso di errore/indisponibilita' di Redis
 * le letture restituiscono {@code null} e le scritture sono ignorate (log), cosi' il chiamante
 * ricade sulla lettura da DB. Le chiavi sono prefissate dal namespace di servizio.
 */
@ApplicationScoped
public class CacheHelper {

    private static final Logger log = LoggerFactory.getLogger(CacheHelper.class);

    private static final String METRIC_NAME = "parer.fascicolo.cache";

    private final String namespace;
    private final Duration ttlParamApplic;
    private final Duration ttlDecErrore;
    private final Duration ttlBackend;
    // null se la cache e' disattivata (da configurazione o per client Redis non attivo)
    private final ValueCommands<String, String> stringCache;

    @Inject
    public CacheHelper(Instance<RedisDataSource> redisDataSource,
            @ConfigProperty(name = "parer.fascicolo.cache.enabled", defaultValue = "true") boolean enabled,
            @ConfigProperty(name = "parer.fascicolo.cache.namespace", defaultValue = "versamento-fascicolo-v3") String namespace,
            @ConfigProperty(name = "parer.fascicolo.cache.ttl-param-applic", defaultValue = "PT15M") Duration ttlParamApplic,
            @ConfigProperty(name = "parer.fascicolo.cache.ttl-dec-errore", defaultValue = "PT1H") Duration ttlDecErrore,
            @ConfigProperty(name = "parer.fascicolo.cache.ttl-backend", defaultValue = "PT1H") Duration ttlBackend) {
        this.namespace = namespace;
        this.ttlParamApplic = ttlParamApplic;
        this.ttlDecErrore = ttlDecErrore;
        this.ttlBackend = ttlBackend;
        this.stringCache = enabled ? resolveCommands(redisDataSource) : null;
        log.atInfo().log("Cache distribuita (Redis) abilitata={} (namespace='{}')",
                stringCache != null, namespace);
    }

    /**
     * Il client Redis e' inattivo se non configurato (es. dev/test senza host): in tal caso la
     * cache viene disattivata e si legge sempre dal DB.
     */
    private static ValueCommands<String, String> resolveCommands(
            Instance<RedisDataSource> redisDataSource) {
        try {
            return redisDataSource.get().value(String.class);
        } catch (InactiveBeanException e) {
            log.atWarn().log(
                    "Client Redis non attivo (quarkus.redis.hosts non configurato): cache distribuita disattivata");
            return null;
        }
    }

    public String getParamApplic(String key) {
        return get(key);
    }

    public void putParamApplic(String key, String value) {
        put(key, value, ttlParamApplic);
    }

    /**
     * @param key chiave
     *
     * @return id del {@code DecErrSacer} in cache, {@code null} se assente o in caso di errore
     */
    public Long getDecErroreId(String key) {
        String value = get(key);
        try {
            return value == null ? null : Long.valueOf(value);
        } catch (NumberFormatException e) {
            log.atWarn().log("Valore non valido per la chiave {} nella cache distribuita", key);
            return null;
        }
    }

    public void putDecErroreId(String key, long id) {
        put(key, String.valueOf(id), ttlDecErrore);
    }

    /**
     * Configurazioni backend / object storage non sensibili (le credenziali non sono mai in cache)
     *
     * @param key chiave
     *
     * @return valore in cache, {@code null} se assente o in caso di errore
     */
    public String getBackendValue(String key) {
        return get(key);
    }

    public void putBackendValue(String key, String value) {
        put(key, value, ttlBackend);
    }

    private String get(String key) {
        if (stringCache == null) {
            return null;
        }
        String namespacedKey = namespacedKey(key);
        try {
            String value = stringCache.get(namespacedKey);
            log.atDebug().log("Cache distribuita {} chiave {}", value == null ? "MISS" : "HIT",
                    namespacedKey);
            count(value == null ? "miss" : "hit");
            return value;
        } catch (Exception e) {
            log.atWarn().log("Errore nel recupero della chiave {} dalla cache distribuita: {}",
                    namespacedKey, e.getMessage());
            count("error");
            return null;
        }
    }

    private void put(String key, String value, Duration ttl) {
        if (stringCache == null || value == null) {
            return;
        }
        String namespacedKey = namespacedKey(key);
        try {
            stringCache.setex(namespacedKey, ttl.toSeconds(), value);
            log.atDebug().log("Cache distribuita PUT chiave {} (ttl {} s)", namespacedKey,
                    ttl.toSeconds());
            count("put");
        } catch (Exception e) {
            log.atWarn().log(
                    "Errore nell'aggiornamento della chiave {} nella cache distribuita: {}",
                    namespacedKey, e.getMessage());
            count("error");
        }
    }

    private String namespacedKey(String key) {
        return namespace + ":" + key;
    }

    // metriche aggregate (hit/miss/put/error) esposte via Micrometer
    private static void count(String result) {
        Metrics.counter(METRIC_NAME, "result", result).increment();
    }
}
