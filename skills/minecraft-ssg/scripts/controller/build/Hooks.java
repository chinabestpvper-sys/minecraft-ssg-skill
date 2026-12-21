import java.io.*;import java.nio.file.*;import java.util.jar.*;import org.objectweb.asm.*;import static org.objectweb.asm.Opcodes.*;
public class Hooks{
 public static void main(String[] args)throws Exception{
 String dir=args[1];
 try(JarFile f=new JarFile(args[0])){
 for(String n:new String[]{"net/minecraft/client/gui/Gui","net/minecraft/client/Minecraft","net/minecraft/client/MouseHandler","net/minecraft/client/renderer/ItemInHandRenderer","net/minecraft/client/Camera","net/minecraft/server/MinecraftServer","net/minecraft/world/entity/boss/enderdragon/phases/DragonHoldingPatternPhase"}){
 ClassReader cr=new ClassReader(f.getInputStream(f.getJarEntry(n+".class")));ClassWriter w=new ClassWriter(cr,n.endsWith("/DragonHoldingPatternPhase")?ClassWriter.COMPUTE_FRAMES:ClassWriter.COMPUTE_MAXS);
 cr.accept(new ClassVisitor(ASM9,w){
 public MethodVisitor visitMethod(int a,String name,String sig,String gen,String[] ex){
 MethodVisitor v=super.visitMethod(a,name,sig,gen,ex);
 return new MethodVisitor(ASM9,v){
 
 public void visitCode(){super.visitCode();
 if(name.equals("tick")&&sig.equals("()V")&&n.endsWith("/Minecraft")){mv.visitVarInsn(ALOAD,0);mv.visitMethodInsn(INVOKESTATIC,"tas/T","run","(L"+n+";)V",false);}}
 public void visitInsn(int op){
 if(op==RETURN&&name.equals("doServerTick")&&n.endsWith("/DragonHoldingPatternPhase")){
   String entity="Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;",vec="Lnet/minecraft/world/phys/Vec3;";
   mv.visitVarInsn(ALOAD,0);
   mv.visitVarInsn(ALOAD,0);mv.visitFieldInsn(GETFIELD,n,"dragon",entity);
   mv.visitVarInsn(ALOAD,0);mv.visitFieldInsn(GETFIELD,n,"targetLocation",vec);
   mv.visitMethodInsn(INVOKESTATIC,"tas/Course","opening","("+entity+vec+")"+vec,false);
   mv.visitFieldInsn(PUTFIELD,n,"targetLocation",vec);
 }
 if(op==RETURN&&name.equals("tickServer")&&n.endsWith("/MinecraftServer")){
   mv.visitVarInsn(ALOAD,0);mv.visitMethodInsn(INVOKESTATIC,"tas/Course","afterTick","(L"+n+";)V",false);
 }
 if(op==RETURN&&name.equals("render")&&n.endsWith("/gui/Gui")&&sig.startsWith("(Lcom/mojang/blaze3d/vertex/PoseStack;")){mv.visitMethodInsn(INVOKESTATIC,"tas/T","timer","()V",false);}

 super.visitInsn(op);}
 public void visitMethodInsn(int op,String owner,String m,String d,boolean i){
 // A controller can hold attack while the OS pointer is outside the window.
 // Keep vanilla targeting, attack key checks, block progress and cooldowns.
 if(n.endsWith("/Minecraft")&&name.equals("handleKeybinds")&&owner.equals("net/minecraft/client/MouseHandler")&&m.equals("isMouseGrabbed")&&d.equals("()Z")){
   super.visitMethodInsn(INVOKESTATIC,"tas/AutoMouse","holding","(Lnet/minecraft/client/MouseHandler;)Z",false);return;
 }
 if(((n.endsWith("/Camera")&&name.equals("setup")&&owner.equals("net/minecraft/world/entity/Entity"))||(n.endsWith("/ItemInHandRenderer")&&name.equals("renderHandsWithItems")&&owner.equals("net/minecraft/client/player/LocalPlayer")))&&(m.equals("getViewYRot")||m.equals("getViewXRot"))){super.visitMethodInsn(INVOKESTATIC,"tas/T",m,"(Lnet/minecraft/world/entity/Entity;F)F",false);return;}
 if(n.endsWith("/MouseHandler")&&name.equals("turnPlayer")&&m.equals("turn")&&d.equals("(DD)V")&&owner.equals("net/minecraft/client/player/LocalPlayer")){super.visitMethodInsn(INVOKESTATIC,"tas/Live","mouseTurn","(L"+owner+";DD)V",false);return;}
 super.visitMethodInsn(op,owner,m,d,i);
 }};}
 },0);Path dst=Paths.get(dir,n+".class");Files.createDirectories(dst.getParent()); Files.write(dst,w.toByteArray());
 }}
 }
}
