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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class XmlFascCacheTest {

    private static String xsd(String comment) {
        return "<xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"><!-- " + comment
                + " --><xs:element name=\"a\" type=\"xs:string\"/></xs:schema>";
    }

    @Test
    void sameXsd_compiledOnce() throws Exception {
        XmlFascCache cache = new XmlFascCache();

        assertSame(cache.getOrCompileSchema(xsd("x"), null),
                cache.getOrCompileSchema(xsd("x"), null));
    }

    @Test
    void xsdWithSameHashCode_notShared() throws Exception {
        // "Aa" e "BB" hanno lo stesso String.hashCode()
        String first = xsd("Aa");
        String second = xsd("BB");
        assertEquals(first.hashCode(), second.hashCode());

        XmlFascCache cache = new XmlFascCache();

        assertNotSame(cache.getOrCompileSchema(first, null),
                cache.getOrCompileSchema(second, null));
    }
}
