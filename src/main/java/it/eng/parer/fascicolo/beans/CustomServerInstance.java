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

package it.eng.parer.fascicolo.beans;

import java.net.InetAddress;
import java.net.UnknownHostException;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.quarkus.runtime.Startup;
import it.eng.parer.fascicolo.beans.exceptions.AppGenericRuntimeException;
import it.eng.parer.fascicolo.beans.utils.Costanti.ErrorCategory;
import it.eng.parer.idpjaas.serverutils.AppServerInstance;
import jakarta.annotation.PostConstruct;
import jakarta.inject.Singleton;

/**
 * Estende la classe della libreria idp-jaas-rdbms (selezione dell'indirizzo del server) e rende
 * disponibile, calcolato una sola volta all'avvio, il nome completo dell'istanza (host/uuid).
 */
@Singleton
@Startup
public class CustomServerInstance extends AppServerInstance {

    private static final Logger log = LoggerFactory.getLogger(CustomServerInstance.class);
    private String servername;

    @ConfigProperty(name = "quarkus.uuid")
    String instanceUUID;

    @PostConstruct
    protected void initSingleton() {
        try {
            log.atInfo().log("Inizializzazione singleton CustomServerInstance...");
            InetAddress address = this.getMyHostAddress();

            log.atInfo().log("Indirizzo IP del server: {}", address.getHostAddress());
            log.atInfo().log("        Nome del server: {}", address.getCanonicalHostName());

            log.atInfo().log("Instance UUID: {}", instanceUUID);

            servername = address.getCanonicalHostName() + "/" + instanceUUID;
            log.atInfo().log("Il nome completo dell'istanza in esecuzione è {}", servername);

        } catch (UnknownHostException ex) {
            throw new AppGenericRuntimeException(ex, ErrorCategory.INTERNAL_ERROR);
        }
    }

    public String getName() {
        return servername;
    }
}
