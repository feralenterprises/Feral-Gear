package com.feralenterprises.feralgear;
import java.lang.reflect.*;
import java.util.*;
import net.runelite.api.Client;
import net.runelite.api.ScriptEvent;
import net.runelite.api.widgets.*;
import net.runelite.client.plugins.banktags.tabs.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;
import org.junit.Test;

public class RailSimulationTest {
    private static <T> T mock(Class<T> c, InvocationHandler h) {
        return c.cast(Proxy.newProxyInstance(c.getClassLoader(),new Class[]{c},h));
    }
    static class Node implements InvocationHandler {
        int x,y,w,h,sprite=-1,item=-1;
        boolean hidden;
        int failAt;
        String action;
        Widget[] children=new Widget[0];
        JavaScriptCallback op;
        Widget widget=mock(Widget.class,this);
        Node add() {
            Node n=new Node();
            children=Arrays.copyOf(children,children.length+1);
            children[children.length-1]=n.widget;
            return n;
        }
        Node at(int i){return (Node)Proxy.getInvocationHandler(children[i]);}
        void click(){
            op.run(mock(ScriptEvent.class,(p,m,a)->m.getName().equals("getSource")?widget:1));
        }
        public Object invoke(Object p,Method m,Object[] a) {
            switch(m.getName()){
                case "getName":return "";
                case "getChildren":return children;
                case "setChildren":children=(Widget[])a[0];break;
                case "createChild":
                    Widget child=add().widget;
                    if(children.length==failAt)throw new IllegalStateException("interrupted append");
                    return child;
                case "getSpriteId":return sprite;
                case "setSpriteId":sprite=(int)a[0];break;
                case "getItemId":return item;
                case "setItemId":item=(int)a[0];break;
                case "getOriginalX":return x;
                case "getOriginalY":return y;
                case "getOriginalWidth":return w;
                case "getOriginalHeight":case "getHeight":return h;
                case "setPos":x=(int)a[0];y=(int)a[1];break;
                case "setSize":w=(int)a[0];h=(int)a[1];break;
                case "setHidden":hidden=(boolean)a[0];break;
                case "isHidden":case "isSelfHidden":return hidden;
                case "setAction":action=(String)a[1];break;
                case "setOnOpListener":op=a[0]==null?null:(JavaScriptCallback)((Object[])a[0])[0];break;
                case "setClickMask":case "setHasListener":case "setBorderType":case "setItemQuantity":
                case "setName":case "revalidate":break;
                default:throw new AssertionError(m.getName());
            }
            return widget;
        }
    }

    @Test public void nativeTabs() {
        Node root=new Node();
        Client client=mock(Client.class,(p,m,a)->root.widget);
        Node scroll=root.add();
        scroll.y=61; scroll.h=205;
        root.add().sprite=TabSprites.UP_ARROW.getSpriteId();
        root.add().sprite=TabSprites.DOWN_ARROW.getSpriteId();
        root.add().sprite=TabSprites.NEW_TAB.getSpriteId();
        Session session=new Session(DATA,new Memory());
        Session.View viewForRail=session.observe("a",ModeTest.example(),true,12);
        BankViews views=new BankViews(new BankViews.Port(){
            String tag;
            public String active(){return tag;}
            public void open(Layout l, boolean prep){
                assertArrayEquals(BankViews.positions(viewForRail, prep), l.getLayout());
                tag=l.getTag();
            }
            public void close(){tag=null;}
            public void release(String n){}
        });
        BankRail rail=new BankRail(client,prep->views.toggle(true,prep,viewForRail));
        for(int count=0; count<=10; count++){
            root.children=Arrays.copyOf(root.children,4);
            for(int i=0;i<count;i++){
                Node bg=root.add(); bg.sprite=TabSprites.TAB_BACKGROUND.getSpriteId();
                bg.hidden=root.add().hidden=i<Math.max(0,count-5);
            }
            int base=root.children.length;
            rail.update(viewForRail,views);
            for(int i=0;i<10;i++)rail.layout();
            assertEquals(base+4,root.children.length);
            assertEquals(62,root.at(base).y);
            assertTrue(root.at(base+2).y > root.at(base).y);
            int y=root.at(base+2).y+root.at(base+2).h;
            for(int i=4;i<base;i+=2){
                Node bg=root.at(i);
                if(bg.hidden)continue;
                assertTrue(bg.y>=y);y=bg.y+bg.h;
                assertTrue(y<=266);
            }
            assertEquals("Pre-Pot",root.at(base).action);
            assertEquals("Best in Bank",root.at(base+3).action);
            root.at(base+1).click();assertTrue(views.active(true));
            root.at(base).click();assertFalse(views.active(true));
            root.at(base+2).click();assertTrue(views.active(false));
            root.at(base+3).click();assertFalse(views.active(false));
            if(count%2==0){
                rail.clear();assertEquals(base,root.children.length);
                if(count>0)assertEquals(0,root.at(base-2).h);
            }
        }
    }
    @Test public void scrollOrderAndRepeatedDisableWithTwelvePlayerTabs() {
        Node root = new Node();
        Node scroll = root.add();
        scroll.y = 61;
        root.add().sprite = TabSprites.UP_ARROW.getSpriteId();
        root.add().sprite = TabSprites.DOWN_ARROW.getSpriteId();
        root.add().sprite = TabSprites.NEW_TAB.getSpriteId();
        for (int i = 0; i < 12; i++) {
            root.add().sprite = TabSprites.TAB_BACKGROUND.getSpriteId();
            root.add().item = 1000 + i;
        }
        Widget[] original = root.children.clone();
        BankRail rail = new BankRail(mock(Client.class, (p,m,a) -> root.widget), prep -> fail());
        Session.View view = new Session(DATA, new Memory()).observe("a", ModeTest.example(), true, 1);
        BankViews filters = new BankViews(null);
        for (int rows : new int[]{5,9,4,12}) {
            scroll.h = rows * 41;
            for (int offset = 0; offset <= 12 - rows; offset++) {
                for (int i = 0; i < 12; i++)
                    root.at(4+2*i).hidden = root.at(5+2*i).hidden = i < offset || i >= offset + rows;
                rail.update(view, filters);
                assertEquals(original.length+4, root.children.length);
                assertEquals(62, root.at(original.length).y);
                int y = root.at(original.length+2).y + root.at(original.length+2).h;
                for (int i = 0; i < 12; i++) {
                    Node tab = root.at(4+2*i);
                    assertSame(original[4+2*i], tab.widget);
                    assertEquals(1000+i, root.at(5+2*i).item);
                    assertEquals(i < offset || i >= offset + rows, tab.hidden);
                    if (tab.hidden) continue;
                    assertTrue(tab.y >= y);
                    y = tab.y + tab.h;
                }
                assertTrue(y <= scroll.y + scroll.h + 1);
                assertTrue(root.at(original.length+2).y + root.at(original.length+2).h <= scroll.y + scroll.h + 1);
            }
            Node stale = root.at(original.length);
            rail.clear();
            rail.clear();
            assertNull(stale.op);
            assertTrue(stale.hidden);
            assertEquals(original.length,root.children.length);
            for (int i = 0; i < original.length; i++) assertSame(original[i],root.children[i]);
        }
    }

    @Test public void failedAppendRollsBackAndWaitsForFreshControls() {
        for (int failure=1; failure<=4; failure++) {
            Node root=new Node();
            root.add().h=205;
            root.add().sprite=TabSprites.UP_ARROW.getSpriteId();
            root.add().sprite=TabSprites.DOWN_ARROW.getSpriteId();
            root.add().sprite=TabSprites.NEW_TAB.getSpriteId();
            Node player=root.add(); player.sprite=TabSprites.TAB_BACKGROUND.getSpriteId();
            player.y=73; player.h=39; root.add().w=36;
            Widget[] original=root.children.clone();
            root.failAt=original.length+failure;
            BankRail rail=new BankRail(mock(Client.class,(p,m,a)->root.widget),prep->fail());
            Session.View view=new Session(DATA,new Memory()).observe("a",ModeTest.example(),true,1);
            assertThrows(IllegalStateException.class,()->rail.update(view,new BankViews(null)));
            root.failAt=0;
            rail.layout();
            assertArrayEquals(original, root.children);
            root.children[0]=new Node().widget;
            root.at(0).h=164;
            rail.layout();
            assertEquals(original.length+4,root.children.length);
            rail.clear();
            assertEquals(73,player.y);
            assertEquals(39,player.h);
        }
    }

    @Test public void unloadingNeverMutatesRetiredWidgetsAndOldClicksStayInert() {
        Node root = new Node();
        root.add().h=205;
        root.add().sprite=TabSprites.UP_ARROW.getSpriteId();
        root.add().sprite=TabSprites.DOWN_ARROW.getSpriteId();
        root.add().sprite=TabSprites.NEW_TAB.getSpriteId();
        int[] count={0};
        BankRail rail=new BankRail(mock(Client.class,(p,m,a)->root.widget),prep->count[0]++);
        Session.View view = new Session(DATA,new Memory()).observe("a",ModeTest.example(),true,1);
        rail.update(view,new BankViews(null));
        Node retired=root.at(4);
        Widget[] before=root.children;
        rail.unload();
        assertSame(before,root.children);
        assertNotNull(retired.op);
        assertFalse(retired.hidden);
        retired.click();
        assertEquals(0,count[0]);
        root.children=Arrays.copyOf(before,4);
        rail.update(view,new BankViews(null));
        retired.click();
        assertEquals(0,count[0]);
        root.at(4).click();
        assertEquals(1,count[0]);
        rail.clear();
        assertEquals(4,root.children.length);
    }
    @Test public void replacingNativeControlsKeepsNewWidgetsAndDoesNotDuplicateFeralTabs() {
        Node root=new Node();
        root.add().h=205;
        root.add().sprite=TabSprites.UP_ARROW.getSpriteId();
        root.add().sprite=TabSprites.DOWN_ARROW.getSpriteId();
        root.add().sprite=TabSprites.NEW_TAB.getSpriteId();
        Node tab=root.add(); tab.sprite=TabSprites.TAB_BACKGROUND.getSpriteId();
        root.add();
        BankRail rail=new BankRail(mock(Client.class,(p,m,a)->root.widget), prep->fail());
        Session.View view=new Session(DATA,new Memory()).observe("a",ModeTest.example(),true,1);
        rail.update(view,new BankViews(null));
        Node replacement=new Node();
        replacement.h=205;
        root.children[0]=replacement.widget;
        rail.layout();
        assertEquals(10, root.children.length);
        rail.clear();
        assertSame(replacement.widget, root.children[0]);
        assertEquals(6,root.children.length);
        assertEquals(0,tab.h);
    }

    @Test public void resizingTheRailDoesNotAppendAndRemoveTabsEveryFrame() {
        Node root=new Node();
        root.add().h=41;
        root.add().sprite=TabSprites.UP_ARROW.getSpriteId();
        root.add().sprite=TabSprites.DOWN_ARROW.getSpriteId();
        root.add().sprite=TabSprites.NEW_TAB.getSpriteId();
        for(int i=0;i<7;i++){
            root.add().sprite=TabSprites.TAB_BACKGROUND.getSpriteId();
            root.add();
        }
        BankRail rail=new BankRail(mock(Client.class,(p,m,a)->root.widget),prep->fail());
        root.failAt=19;
        Session.View view=new Session(DATA,new Memory()).observe("a",ModeTest.example(),true,1);
        rail.update(view,new BankViews(null));
        for(int i=0;i<50;i++)rail.layout();
        assertEquals(18,root.children.length);
        root.failAt=0;
        root.at(0).h=246;
        rail.layout();
        assertEquals(22,root.children.length);
        rail.clear();
    }
}
