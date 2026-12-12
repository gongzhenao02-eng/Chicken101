import java.nio.file.*;
import java.util.*;
public class PortTest {
 public static void main(String[] args)throws Exception{
  var dir=Files.createTempDirectory("dku25-port");
  var src=Path.of(args[0]);var files=SavePort.collect(src,"VISITOR");var file=dir.resolve("guest.zip");
  SavePort.write(file,"VISITOR",files);var pack=SavePort.unpack(file);var target=dir.resolve("restored");
  int a=SavePort.install(pack,target,true),b=SavePort.install(pack,target,true);
  if(a!=2||b!=0)throw new AssertionError();
  Files.writeString(target.resolve("save.properties"),"newer");
  try{SavePort.install(pack,target,true);throw new AssertionError();}catch(java.io.IOException expected){}
  try{SavePort.validate("companion.properties","schemaVersion=900\n".getBytes(),"VISITOR");throw new AssertionError();}catch(java.io.IOException expected){}
  Files.writeString(file,"broken");
  try{SavePort.unpack(file);throw new AssertionError();}catch(java.io.IOException expected){}
  System.out.println("PASS · 2 files, repeat added 0, conflict and invalid or future versions rejected");
 }
}
