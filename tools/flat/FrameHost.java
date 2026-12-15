import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import javax.swing.*;
import javax.swing.text.JTextComponent;

/**
 * The original panel is the game. Paint it directly into a lossless frame buffer.
 * A private child process serves a single viewer over stdin/stdout. No screen capture.
 */
public final class FrameHost {
    static final int W=1200,H=760;
    private final BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    private final JFrame window=new JFrame(Main.TITLE);
    private GamePanel game;
    private static boolean journal;
    // No text fields, profile or account identifiers are sent as HUD state.
    private int state() { return game==null ? 0 : game.journalState(); }
    private Component pressed;
    private JTextComponent text;
    private long lastInput=System.nanoTime();
    private volatile boolean closing;
    private final CountDownLatch finished=new CountDownLatch(1);
    FrameHost(){
        window.setUndecorated(true);
        login();
        new Timer(250,e->{if(game!=null&&System.nanoTime()-lastInput>1_000_000_000L)game.clearInput();}).start();
    }
    private void login(){show(new LoginPanel(session->play(session,true,null)));}
    private void show(JComponent root){
        pressed=null;text=null;window.setContentPane(root);root.setPreferredSize(new Dimension(W,H));
        window.pack();window.validate();
    }
    private void play(PlayerSession session,boolean announce,GamePanel.IndoorVisit visit){
        game=new GamePanel(session,announce);
        game.externalHud(journal);
        game.setSessionActions(()->{
            var where=game.indoorVisit();finish(()->play(session,false,where));
        },()->finish(this::login));
        show(game);game.restoreIndoorVisit(visit);game.start();
    }
    private void finish(Runnable next){
        if(game==null){next.run();return;}
        GamePanel previous=game;
        previous.clearInput();
        previous.finishSession(ok->{
            if(!ok&&!closing){previous.resumeSession();return;}
            if(!ok)System.err.println("Save interrupted");
            previous.stop();game=null;next.run();
        });
    }
    private Component component(int x,int y){
        Component c=SwingUtilities.getDeepestComponentAt(window.getContentPane(),x,y);
        if(c!=null){
            var list=SwingUtilities.getAncestorOfClass(JComboBox.class,c);
            if(list!=null)return list;
        }
        while(c!=null&&!(c instanceof AbstractButton||c instanceof JTextComponent||c instanceof JComboBox
            || c instanceof JList || c==game || c.getMouseListeners().length>0))c=c.getParent();
        return c;
    }
    private void mouse(String op,int x,int y,int rotation){
        var root=window.getContentPane();
        if(x<0||y<0||x>=W||y>=H){pressed=null;return;}
        Component c=component(x,y);
        if(op.equals("press")){
            pressed=c;text=c instanceof JTextComponent t&&t.isEnabled()&&t.isEditable()?t:null;
            if(game!=null)game.clearInput();
        }
        if(op.equals("wheel")){
            c=SwingUtilities.getDeepestComponentAt(root,x,y);
            while(c!=null&&c!=game&&c.getMouseWheelListeners().length==0)c=c.getParent();
            if(c!=null){
                var p=SwingUtilities.convertPoint(root,x,y,c);
                c.dispatchEvent(new MouseWheelEvent(c,MouseEvent.MOUSE_WHEEL,System.currentTimeMillis(),0,p.x,p.y,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,3,rotation));
            }
            return;
        }
        if(pressed!=null&&!op.equals("press"))c=pressed;
        if(c==null||!c.isEnabled())return;
        var p=SwingUtilities.convertPoint(root,x,y,c);
        // A native popup cannot be painted into the backing canvas. Cycle entries
        // in the same model and dispatch the original selection listeners.
        if(c instanceof JComboBox<?> box){
            if(op.equals("release")&&box.contains(p)&&box.getItemCount()>0)
                box.setSelectedIndex((box.getSelectedIndex()+1)%box.getItemCount());
            if(op.equals("release"))pressed=null;
            return;
        }
        int id=switch(op){case "press"->MouseEvent.MOUSE_PRESSED;case "release"->MouseEvent.MOUSE_RELEASED;
            default->pressed==null?MouseEvent.MOUSE_MOVED:MouseEvent.MOUSE_DRAGGED;};
        boolean held=id==MouseEvent.MOUSE_PRESSED||id==MouseEvent.MOUSE_DRAGGED;
        c.dispatchEvent(new MouseEvent(c,id,System.currentTimeMillis(),held?InputEvent.BUTTON1_DOWN_MASK:0,p.x,p.y,x,y,1,false,
            op.equals("move")?0:MouseEvent.BUTTON1));
        if(op.equals("release")){
            if(c.contains(p))c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_CLICKED,System.currentTimeMillis(),0,p.x,p.y,x,y,1,false,MouseEvent.BUTTON1));
            pressed=null;
        }
    }
    private boolean editing(){
        for(Component c=text;c!=null&&c.isVisible();c=c.getParent())if(c==window.getContentPane())return true;
        return false;
    }
    private void key(int k,boolean down){
        if(editing()&&k!=KeyEvent.VK_ESCAPE){
            if(down){
                if(k==KeyEvent.VK_ENTER&&text instanceof JTextField f)f.postActionEvent();
                else if(k==KeyEvent.VK_TAB){var all=new java.util.ArrayList<JTextComponent>();fields(window.getContentPane(),all);
                    if(!all.isEmpty())text=all.get((all.indexOf(text)+1)%all.size());}
                else {
                    var ks=KeyStroke.getKeyStroke(k,0);
                    var action=text.getActionMap().get(text.getInputMap().get(ks));
                    if(action!=null&&action.isEnabled())action.actionPerformed(new ActionEvent(text,0,""));
                }
            }
            return;
        }
        if(k==KeyEvent.VK_ESCAPE)text=null;
        if(game==null)return;
        var a=game.getActionMap().get(k==KeyEvent.VK_F6?"campus-navigation":k+(down?"_pressed":"_released"));
        if(a!=null&&(down||k!=KeyEvent.VK_F6))a.actionPerformed(new ActionEvent(game,0,""));
    }
    private void fields(Container c,java.util.List<JTextComponent> result){
        for(Component a:c.getComponents())if(a.isVisible()){
            if(a instanceof JTextComponent t&&t.isEditable())result.add(t);else if(a instanceof Container p)fields(p,result);
        }
    }
    private void input(String command){
        var a=command.split(" ");if(a.length==0||a[0].isEmpty())return;
        int n=a.length>1?Integer.parseInt(a[1]):0;
        switch(a[0]){
            case "journal"->{if(journal&&game!=null&&!editing())game.journalAction(n);}
            case "clear"->{if(game!=null)game.clearInput();pressed=null;}
            case "press","release","move","wheel"->mouse(a[0],n,Integer.parseInt(a[2]),a.length>3?Integer.parseInt(a[3]):0);
            case "down","up"->key(n,a[0].equals("down"));
            case "char"->{if(editing()&&Character.isValidCodePoint(n)&&n>=32)text.replaceSelection(Character.toString(n));}
        }
    }
    void paint(String commands){
        lastInput=System.nanoTime();
        for(var c:commands.split(";"))try{input(c);}catch(IllegalArgumentException|IndexOutOfBoundsException ignored){}
        window.validate();
        var g=image.createGraphics();
        try{window.getContentPane().paint(g);}finally{g.dispose();}
    }
    static void rgba(BufferedImage image,byte[] buffer){
        int[] pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        int j=1;for(int rgb:pixels){buffer[j++]=(byte)(rgb>>16);buffer[j++]=(byte)(rgb>>8);buffer[j++]=(byte)rgb;buffer[j++]=(byte)255;}
    }
    public static void main(String[] args)throws Exception{
        var output=new BufferedOutputStream(new FileOutputStream(FileDescriptor.out),65536);
        System.setOut(System.err);
        Desktop25.profile(args.length>0&&args[0].equals("godot")?"godot":"web");
        journal=args.length>1&&args[1].equals("journal1");
        var ref=new FrameHost[1];
        SwingUtilities.invokeAndWait(()->{CampusTheme.install();ref[0]=new FrameHost();});
        var host=ref[0];
        var input=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.US_ASCII));
        var data=new byte[(journal?3:1)+4*W*H];
        try{
            for(String line;(line=input.readLine())!=null&&!line.equals("quit");){
                String commands=line;
                SwingUtilities.invokeAndWait(()->{host.paint(commands);data[0]=(byte)(host.editing()?1:0);
                    if(journal){data[data.length-2]=1;data[data.length-1]=(byte)host.state();}
                });
                rgba(host.image,data);output.write(data);output.flush();
            }
        }finally{
            host.closing=true;
            SwingUtilities.invokeLater(()->host.finish(()->{host.window.dispose();host.finished.countDown();}));
            host.finished.await(10,TimeUnit.SECONDS);System.exit(0);
        }
    }
}
