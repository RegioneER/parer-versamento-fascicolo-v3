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

package it.eng.parer.fascicolo.beans.utils;

import java.util.StringJoiner;

public class CacheUtil {

    private static final String SEPARATOR = "|";

    private CacheUtil() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * Genera la chiave di cache a partire dal prefisso e dalle parti indicate, separate da
     * {@value #SEPARATOR}. Le parti null sono rappresentate come stringa vuota.
     *
     * @param prefix prefisso della chiave
     * @param parts  parti della chiave (possono essere null)
     *
     * @return chiave generata
     */
    public static String genCacheKey(String prefix, Object... parts) {
        StringJoiner joiner = new StringJoiner(SEPARATOR).add(prefix);
        for (Object part : parts) {
            joiner.add(part == null ? "" : part.toString());
        }
        return joiner.toString();
    }
}
