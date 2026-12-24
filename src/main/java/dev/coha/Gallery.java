package dev.coha;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import java.util.*;
import static dev.coha.OpenModels.*;
import static dev.coha.Words.t;

final class Gallery extends Screen {
    private final Screen parent;
    private EditBox search;
    private int group,page,menu,mx,my,scroll,maxScroll;
    private long opened;
    private boolean welcome;
    private final List<Hit> hits = new ArrayList<>();
    private record Hit(int x,int y,int w,int h,Runnable run) {
        boolean inside(double a,double b) { return a>=x && a<x+w && b>=y && b<y+h; }
    }

    Gallery(Screen parent) {
        super(Component.literal("OpenModels"));
        this.parent=parent;
        welcome=config.welcome;
        initProfile();
        var mc=net.minecraft.client.Minecraft.getInstance();
        var id=mc.player==null ? mc.getUser().getProfileId() : mc.player.getUUID();
        if (id!=null) Cloud.playerId=id.toString().replace("-","");
        Cloud.refresh();
    }

    @Override protected void init() {
        search = addRenderableWidget(new EditBox(font,14,16,width-221,12,Component.literal(t(0))));
        search.setBordered(false);
        search.setHint(Component.literal(t(0)));
        search.setResponder(s->{page=0; scroll=0;});
        search.setMaxLength(40);
    }

    @Override public void onClose() {
        if (welcome) dismiss();
        else if (menu!=0) menu=0;
        else minecraft.setScreen(parent);
    }

    private void dismiss() {
        welcome=config.welcome=false;
        save();
    }

    private void toggle(int id) {
        menu=menu==id?0:id;
        opened=System.currentTimeMillis();
        setFocused(null);
    }

    private void commit() {
        menu=0;
        saveProfile();
        Cloud.publish(Map.copyOf(profile.selected));
    }

    private void choose(Cloud.Entry entry,Cloud.Category category) {
        profile.selected.put(category.target(),entry.id());
        group=category.id();
        setFocused(null);
        Cloud.load(entry.id());
        commit();
    }

    private void reset(boolean all) {
        if (all) profile.selected.clear();
        else for (var entry:Cloud.catalog) {
            if (entry.category()==group) profile.selected.values().remove(entry.id());
        }
        commit();
    }

    private void move(int delta) {
        scroll=Math.clamp(scroll+delta,0,maxScroll);
    }

    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (!welcome && menu==0 && x>=8 && x<=Math.clamp(width/6,94,142)+8 && y>=35 && y<height-35) {
            move(-(int)Math.signum(vertical));
            return true;
        }
        return super.mouseScrolled(x,y,horizontal,vertical);
    }

    private void donate(boolean telegram) {
        dismiss();
        menu=0;
        Util.getPlatform().openUri(telegram?"https://t.me/tribute/app?startapp=dXiv":"https://web.tribute.tg/d/Xiv");
    }

    private void text(GuiGraphics g,String s,int x,int y,int w,int color) {
        if (font.width(s)>w) s=font.plainSubstrByWidth(s,w-7)+"…";
        g.drawCenteredString(font,s,x+w/2,y,color);
    }

    private void box(GuiGraphics g,int x,int y,int w,int h,String s,boolean selected,Runnable run) {
        var hit = new Hit(x,y,w,h,run);
        hits.add(hit);
        boolean hover = hit.inside(mx,my);
        g.fill(x,y,x+w,y+h,hover?0xee35464b:0xc3090b0e);
        if (selected || hover) g.fill(x,y,x+2,y+h,0xffa4efea);
        text(g,s,x+3,y+(h-6)/2,w-6,selected?0xffa4efea:-1);
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta) {
        hits.clear();
        mx=mouseX;
        my=mouseY;
        int side=Math.clamp(width/6,94,142);
        int start=side+12, available=width-start-8;
        int size=Math.clamp(Math.min(available/2,(height-72)/2),68,104);
        int cols=Math.max(1,available/size), rows=Math.max(1,(height-70)/size), capacity=rows*cols;
        g.fill(8,8,width-206,30,0xc3090b0e);
        super.render(g,mouseX,mouseY,delta);
        box(g,width-204,8,70,22,t(4),menu==1,()->toggle(1));
        box(g,width-132,8,100,22,t(5),menu==2,()->toggle(2));
        box(g,width-30,8,22,22,"×",false,this::onClose);
        g.fill(8,35,side+8,height-35,0x88000000);
        String query=search.getValue().strip().toLowerCase(Locale.ROOT);
        var categories=Cloud.categories;
        var matches=categories.stream().filter(c->c.matches(query)).toList();
        if (!query.isEmpty() && matches.size()==1) group=matches.getFirst().id();
        var visible=matches.isEmpty()?categories:matches;
        int slots=Math.max(1,(height-70)/22);
        boolean arrows=visible.size()>slots;
        if (arrows) slots=Math.max(1,(height-110)/22);
        maxScroll=Math.max(0,visible.size()-slots);
        move(0);
        if (arrows) {
            box(g,8,35,side,18,"▲",false,()->move(-1));
            box(g,8,height-53,side,18,"▼",false,()->move(1));
        }
        for (int i=0;i<slots && scroll+i<visible.size();i++) {
            var category=visible.get(scroll+i);
            box(g,8,(arrows?55:35)+i*22,side,22,category.label(),group==category.id(),()->{
                group=category.id();
                page=0;
                if (!query.isEmpty()) {
                    search.setValue("");
                    scroll=categories.indexOf(category);
                }
            });
        }
        Map<Integer,Cloud.Category> index=new HashMap<>();
        for (var category:categories) index.put(category.id(),category);
        var list=Cloud.catalog.stream().filter(e->index.containsKey(e.category())).filter(e->
                query.isEmpty() ? e.category()==group : matches.contains(index.get(e.category())) ||
                (e.name()+" "+e.author()).toLowerCase(Locale.ROOT).contains(query)).toList();
        int pages=Math.max(1,(list.size()+capacity-1)/capacity);
        page=Math.min(page,pages-1);
        if (list.isEmpty()) text(g,Cloud.offline?t(19):Cloud.catalog.isEmpty()?"…":t(21),start,55,available,-1);
        for (int i=0;i<capacity && page*capacity+i<list.size();i++) {
            var entry=list.get(page*capacity+i);
            int x=start+i%cols*size,y=35+i/cols*size,w=size-3;
            var category=index.get(entry.category());
            boolean selected=entry.id().equals(profile.selected.get(category.target()));
            box(g,x,y,w,w,"",selected,()->choose(entry,category));
            if (Cloud.load(entry.id())!=null) {
                float scale=(w-31)/16f;
                g.pose().pushMatrix();
                g.pose().translate(x+15.5f,y+4f).scale(scale,scale);
                previewStack=preview(entry);
                try { g.renderItem(previewStack,0,0); }
                finally { previewStack=null; }
                g.pose().popMatrix();
            } else text(g,Cloud.failures.containsKey(entry.id())?"!":"…",x,y+w/3,w,-1);
            text(g,entry.name(),x+3,y+w-22,w-6,selected?0xffa4efea:-1);
            text(g,t(8)+": "+entry.author(),x+2,y+w-11,w-4,0xffbdc4ca);
        }
        int y=height-29;
        int count=Math.min(5,pages),first=Math.clamp(page-2,0,pages-count);
        for (int i=0;i<count;i++) {
            int p=first+i;
            box(g,8+i*26,y,25,21,""+(p+1),p==page,()->page=p);
        }
        if (Cloud.unconfirmed) text(g,t(20),140,y+6,width-245,0xffffce82);
        box(g,width-98,y,90,21,t(9),menu==3,()->toggle(3));
        if (menu!=0) dropdown(g);
        if (welcome) {
            hits.clear();
            g.nextStratum();
            g.fill(0,0,width,height,0xb0000000);
            int x=width/2-148,top=height/2-54;
            g.fill(x,top,x+296,top+108,0xff15191d);
            g.fill(x,top,x+296,top+2,0xffa4efea);
            text(g,t(12),x,top+14,296,-1);
            text(g,t(13),x+4,top+33,288,0xffccd2d6);
            box(g,x+6,top+53,141,22,t(6),false,()->donate(true));
            box(g,x+149,top+53,141,22,t(7),false,()->donate(false));
            box(g,x+6,top+79,284,22,t(14),false,this::dismiss);
        }
    }

    private void dropdown(GuiGraphics g) {
        g.nextStratum();
        hits.clear();
        int n=menu==1?10:2,h=Math.min(20,(height-40)/n),x=width-(menu==1?232:164);
        int top=menu==3?height-31-n*h:32;
        float progress=Math.min(1,(System.currentTimeMillis()-opened)/170f);
        int clip=(int)(n*h*(1-progress)*(1-progress));
        g.enableScissor(x,top+(menu==3?clip:0),x+156,top+n*h-(menu==3?0:clip));
        g.fill(x,top,x+156,top+n*h,0xff1a2024);
        for (int i=0;i<n;i++) {
            int k=i;
            String label=menu==1?Words.languages[i]:t((menu==2?6:10)+i);
            box(g,x,top+i*h,156,h,label,menu==1 && config.language==i,()->{
                if (menu==1) {
                    config.language=k;
                    save();
                    search.setHint(Component.literal(t(0)));
                    menu=0;
                } else if (menu==2) donate(k==0);
                else reset(k==0);
            });
        }
        g.disableScissor();
    }

    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        for (var hit:hits) if (hit.inside(e.x(),e.y())) {
            hit.run.run();
            return true;
        }
        if (welcome) return true;
        if (menu!=0) {menu=0;return true;}
        return super.mouseClicked(e,twice);
    }
}
