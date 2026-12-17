package dev.kaede.pixelboard;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class HistoryHooksTest {
    static class Row {
        int flags;
        Row(int flags) { this.flags=flags; }
        public int e() { return flags; }
    }
    @Test public void extendsOnlyFilteredRowsAndKeepsSectionHeaders() throws Exception {
        List<Row> rows = new ArrayList<>();
        for (int n=0;n<120;n++) rows.add(new Row(0));
        Row pinned = new Row(1), special = new Row(2);
        rows.add(pinned);
        rows.add(1,special);
        List<Row> stock = new ArrayList<>(rows.subList(0,6));
        stock.remove(special);
        stock.add(0,new Row(0));
        stock.add(pinned);
        List<?> out = HistoryHooks.expand(stock,rows,true,Row.class.getDeclaredMethod("e"));
        assertEquals(101,out.size());
        assertSame(stock.get(0),out.get(0));
        assertSame(pinned,out.get(100));
        assertFalse(out.contains(special));
        assertEquals(7,stock.size());
        stock.remove(2);
        assertSame(stock,HistoryHooks.expand(stock,rows,true,Row.class.getDeclaredMethod("e")));
    }
}
