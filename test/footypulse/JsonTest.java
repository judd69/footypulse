package footypulse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {

    @Test
    void parsesObject() {
        Map<String, Object> m = Json.obj(Json.parse("{\"a\":1,\"b\":\"x\"}"));
        assertEquals(1.0, Json.num(m.get("a")));
        assertEquals("x", Json.str(m.get("b")));
    }

    @Test
    void parsesArrayAndNull() {
        List<Object> a = Json.arr(Json.parse("[1,null,\"y\"]"));
        assertEquals(3, a.size());
        assertNull(a.get(1));
    }

    @Test
    void parsesEscapesAndUnicode() {
        assertEquals("a\"b\nç", Json.str(Json.parse("\"a\\\"b\\n\\u00e7\"")));
    }

    @Test
    void parsesBooleans() {
        assertEquals(Boolean.TRUE, Json.parse("true"));
        assertEquals(Boolean.FALSE, Json.parse(" false "));
    }

    @Test
    void rejectsTrailingData() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{} extra"));
    }

    @Test
    void rejectsUnterminatedString() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse("\"abc"));
    }

    @Test
    void strOrNumHandlesBoth() {
        assertEquals("4328", Json.strOrNum("4328"));
        assertEquals("4328", Json.strOrNum(4328.0));
    }

    @Test
    void escapeQuotesAndControls() {
        assertEquals("a\\\"b\\\\c\\n", Json.escape("a\"b\\c\n"));
        assertTrue(Json.escape("plain").equals("plain"));
    }

    @Test
    void optFieldMissingIsNull() {
        Map<String, Object> m = Json.obj(Json.parse("{\"a\":1}"));
        assertNull(Json.optField(m, "nope"));
    }
}
