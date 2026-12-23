package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Persistent 41-slot inventory loadouts. All inventory changes use normal InventoryMenu clicks. */
public final class LoadoutScreen extends Screen {
    private static final int[] REAL = new int[41];
    private static final Path FILE = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nextvisuals-loadouts.txt");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Map<String, Saved> SAVED = new LinkedHashMap<>();
    private int selected = -1, scroll = 0;
    private String notice = "";

    static {
        for (int i=0;i<9;i++) REAL[i]=36+i;
        for (int i=9;i<=35;i++) REAL[i]=i;
        REAL[36]=45; REAL[37]=8; REAL[38]=7; REAL[39]=6; REAL[40]=5;
        load();
    }

    private record StackData(String id, String data, int count) {
        String key(){ return id + "::" + data; }
        boolean empty(){ return id.isEmpty() || count<=0; }
    }
    private record Saved(String name, String at, StackData[] slots) {}
    private record Move(int from,int to,int amount) {}

    public LoadoutScreen(Screen parent) { super(Component.literal("NextVisuals Loadouts")); }

    private static String identity(ItemStack stack) {
        if (stack.isEmpty()) return "";
        String patch = String.valueOf(stack.getComponentsPatch());
        // Durability is deliberately excluded: used and fresh versions of the same custom item match.
        patch = patch.replaceAll("minecraft:damage(?:=>|=)[^,}]+,?", "");
        return patch;
    }

    private static StackData[] capture() {
        StackData[] out=new StackData[41];
        var player=Minecraft.getInstance().player;
        if(player==null) return out;
        InventoryMenu menu=player.inventoryMenu;
        for(int i=0;i<41;i++){
            ItemStack s=menu.slots.get(REAL[i]).getItem();
            out[i]=s.isEmpty()?new StackData("","",0):new StackData(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(),identity(s),s.getCount());
        }
        return out;
    }

    private static void load() {
        SAVED.clear();
        try {
            if(!Files.exists(FILE)) return;
            for(String line:Files.readAllLines(FILE,StandardCharsets.UTF_8)){
                if(line.isBlank()) continue;
                String[] p=line.split("\\|",-1);
                if(p.length!=43) continue;
                String name=dec(p[0]), at=dec(p[1]); StackData[] slots=new StackData[41];
                for(int i=0;i<41;i++){
                    if(p[i+2].equals("-")) slots[i]=new StackData("","",0);
                    else { String[] v=p[i+2].split("\\.",-1); slots[i]=new StackData(dec(v[0]),dec(v[1]),Integer.parseInt(v[2])); }
                }
                SAVED.put(name,new Saved(name,at,slots));
            }
        } catch(Exception e) { NextVisualsClient.LOGGER.error("Could not read NextVisuals loadouts",e); }
    }
    private static String enc(String s){return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
    private static String dec(String s){return new String(Base64.getUrlDecoder().decode(s),StandardCharsets.UTF_8);}
    private static void persist(){
        try {
            Files.createDirectories(FILE.getParent());
            List<String> lines=new ArrayList<>();
            for(Saved l:SAVED.values()){
                StringBuilder b=new StringBuilder(enc(l.name)).append('|').append(enc(l.at));
                for(StackData s:l.slots) b.append('|').append(s.empty()?"-":enc(s.id)+"."+enc(s.data)+"."+s.count);
                lines.add(b.toString());
            }
            Files.write(FILE,lines,StandardCharsets.UTF_8);
        } catch(Exception e){ NextVisualsClient.LOGGER.error("Could not save NextVisuals loadouts",e); }
    }

    private static int maxStack(StackData s){
        try { return BuiltInRegistries.ITEM.get(net.minecraft.resources.Identifier.parse(s.id)).map(holder -> holder.value().getDefaultMaxStackSize()).orElse(64); }
        catch(Exception ignored){ return 64; }
    }
    private static List<Move> plan(StackData[] target,StackData[] current){
        StackData[] k=current.clone(); int[] c=new int[41]; for(int i=0;i<41;i++) c[i]=k[i].count;
        List<Move> moves=new ArrayList<>();
        for(int s=0;s<41;s++){
            if(target[s].empty()||k[s].empty()||!target[s].key().equals(k[s].key())) continue;
            // already in the desired slot
        }
        for(int s=0;s<41;s++){
            if(target[s].empty()||k[s].empty()||target[s].key().equals(k[s].key())) continue;
            StackData wrong=k[s]; int left=c[s];
            for(int d=0;d<41&&left>0;d++){
                if(d==s||k[d].empty()||!k[d].key().equals(wrong.key())) continue;
                int n=Math.min(left,Math.max(0,maxStack(k[d])-c[d]));
                if(n>0){moves.add(new Move(s,d,n));c[d]+=n;left-=n;}
            }
            for(int d=0;d<41&&left>0;d++){
                if(d==s||!k[d].empty()) continue;
                if(!target[d].empty()&&!target[d].key().equals(wrong.key())) continue;
                int n=Math.min(left,maxStack(wrong)); if(n>0){moves.add(new Move(s,d,n));k[d]=wrong;c[d]=n;left-=n;}
            }
            c[s]=left;if(left==0)k[s]=new StackData("","",0);
        }
        for(int s=0;s<41;s++){
            if(target[s].empty()) continue;
            // If an evacuation was blocked, never overwrite the remaining stack with a different item.
            if(!k[s].empty()&&!k[s].key().equals(target[s].key())) continue;
            int have=!k[s].empty()&&k[s].key().equals(target[s].key())?c[s]:0;
            int need=Math.max(0,target[s].count-have);
            for(int d=0;d<41&&need>0;d++){
                if(d==s||k[d].empty()||!k[d].key().equals(target[s].key())) continue;
                int n=Math.min(need,c[d]); if(n<=0)continue;
                moves.add(new Move(d,s,n)); c[d]-=n; if(c[d]==0)k[d]=new StackData("","",0);
                if(k[s].empty())k[s]=target[s]; c[s]+=n; need-=n;
            }
        }
        return moves;
    }

    private void apply(Saved target){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.gameMode==null){notice="Player is not ready";return;}
        InventoryMenu menu=mc.player.inventoryMenu;
        if(!menu.getCarried().isEmpty()){notice="Empty your cursor first";return;}
        List<Move> moves=plan(target.slots,capture());
        for(Move m:moves){
            int from=REAL[m.from],to=REAL[m.to];
            mc.gameMode.handleInventoryMouseClick(menu.containerId,from,0,ClickType.PICKUP,mc.player);
            for(int i=0;i<m.amount;i++)
                mc.gameMode.handleInventoryMouseClick(menu.containerId,to,1,ClickType.PICKUP,mc.player);
            if(!menu.getCarried().isEmpty())
                mc.gameMode.handleInventoryMouseClick(menu.containerId,from,0,ClickType.PICKUP,mc.player);
        }
        notice="Apply sent: "+moves.size()+" moves";
    }

    private Map<String,Integer> missing(Saved target){
        Map<String,Integer> have=new HashMap<>(),want=new LinkedHashMap<>();
        for(StackData s:capture())if(!s.empty())have.merge(s.key(),s.count,Integer::sum);
        for(StackData s:target.slots)if(!s.empty())want.merge(s.key(),s.count,Integer::sum);
        Map<String,Integer> out=new LinkedHashMap<>();
        for(var e:want.entrySet()){int n=e.getValue()-have.getOrDefault(e.getKey(),0);if(n>0)out.put(e.getKey(),n);}
        return out;
    }
    private String label(String key){
        int sep=key.indexOf("::"); String id=sep<0?key:key.substring(0,sep); int colon=id.indexOf(':'); if(colon>=0)id=id.substring(colon+1);
        return Arrays.stream(id.split("_")).map(x->x.isEmpty()?x:Character.toUpperCase(x.charAt(0))+x.substring(1)).reduce((a,b)->a+" "+b).orElse(id);
    }
    private int px(){return Math.max(5,(width-360)/2);}
    private int py(){return Math.max(5,(height-210)/2);}
    private void box(GuiGraphics g,int x,int y,int w,int h,String text,boolean active){
        g.fill(x,y,x+w,y+h,active?0xFF55317D:0xFF241A36);
        g.fill(x,y,x+w,y+1,active?0xFFE0B4FF:0xFF60477C);
        g.drawCenteredString(font,text,x+w/2,y+6,active?0xFFFFFFFF:0xFF9D8BB8);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xB9080612);
        int x=px(),y=py();g.fill(x-2,y-2,x+362,y+212,0xFF8054E8);g.fill(x,y,x+358,y+208,0xF20B0818);
        g.drawString(font,"NEXTVISUALS  /  LOADOUTS",x+10,y+9,0xFFF0ABFC,true);
        g.drawString(font,"41 slots  •  Hotbar / Inventory / Armor / Offhand",x+10,y+22,0xFFBDA4D7,false);
        int rowY=y+42, visible=6, index=0;
        for(String name:SAVED.keySet()){
            if(index>=scroll&&index<scroll+visible){
                int yy=rowY+(index-scroll)*19; boolean sel=index==selected;
                g.fill(x+9,yy,x+150,yy+18,sel?0xFF503078:0x442B1A49);
                g.drawString(font,name,x+15,yy+5,sel?0xFFFFFFFF:0xFFDCCBFA);
            } index++;
        }
        int bx=x+9,by=y+166;
        box(g,bx,by,68,20,"Save As",true);box(g,bx+72,by,68,20,"Overwrite",selected>=0);
        int rx=x+164;g.drawString(font,"Selected:",rx,y+43,0xFFC4B5FD);
        if(selected>=0&&selected<SAVED.size()){
            Saved s=new ArrayList<>(SAVED.values()).get(selected);
            g.drawString(font,s.name,rx,y+56,0xFFFFFFFF,true);
            g.drawString(font,s.at,rx,y+68,0xFF9D8BC8,false);
            Map<String,Integer> miss=missing(s);g.drawString(font,"Missing items:",rx,y+84,0xFFF0ABFC,true);
            int n=0;for(var e:miss.entrySet()){if(n++>=6)break;g.drawString(font,"x"+e.getValue()+" "+label(e.getKey()),rx,y+97+(n-1)*12,0xFFE9D5FF,false);}
            if(miss.isEmpty())g.drawString(font,"Nothing missing",rx,y+98,0xFF86EFAC,false);
        }else g.drawString(font,"Select a saved loadout",rx,y+57,0xFF9D8BC8,false);
        box(g,rx,y+166,86,20,"Apply",selected>=0);box(g,rx+92,y+166,86,20,"Delete",selected>=0);
        if(!notice.isEmpty())g.drawString(font,notice,x+10,y+194,0xFFF0ABFC,false);
        g.drawString(font,"ESC  Close     UP/DOWN  Select",x+10,y+151,0xFF8F7EB2,false);
        super.render(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e,boolean dbl){
        int x=px(),y=py(),mx=(int)e.x(),my=(int)e.y();
        if(e.button()==0){
            if(mx>=x+9&&mx<x+150&&my>=y+42&&my<y+156){
                int row=(my-(y+42))/19+scroll; if(row>=0&&row<SAVED.size())selected=row; return true;
            }
            if(my>=y+166&&my<y+186){
                if(mx>=x+9&&mx<x+77){String base="Loadout "+(SAVED.size()+1);int n=2;String name=base;while(SAVED.containsKey(name))name="Loadout "+(SAVED.size()+n++);SAVED.put(name,new Saved(name,DATE.format(LocalDateTime.now()),capture()));persist();selected=new ArrayList<>(SAVED.keySet()).indexOf(name);notice="Saved "+name;return true;}
                if(mx>=x+81&&mx<x+149&&selected>=0&&selected<SAVED.size()){String name=new ArrayList<>(SAVED.keySet()).get(selected);SAVED.put(name,new Saved(name,DATE.format(LocalDateTime.now()),capture()));persist();notice="Overwritten "+name;return true;}
                int rx=x+164;if(mx>=rx&&mx<rx+86&&selected>=0&&selected<SAVED.size()){apply(new ArrayList<>(SAVED.values()).get(selected));return true;}
                if(mx>=rx+92&&mx<rx+178&&selected>=0&&selected<SAVED.size()){String name=new ArrayList<>(SAVED.keySet()).get(selected);SAVED.remove(name);persist();selected=Math.min(selected,SAVED.size()-1);notice="Deleted "+name;return true;}
            }
        }
        return super.mouseClicked(e,dbl);
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent e){
        if(e.key()==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        if(e.key()==GLFW.GLFW_KEY_DOWN){selected=Math.min(SAVED.size()-1,selected+1);if(selected<0)selected=0;return true;}
        if(e.key()==GLFW.GLFW_KEY_UP){selected=Math.max(0,selected-1);return true;}
        return super.keyPressed(e);
    }
    @Override public boolean isPauseScreen(){return false;}
}