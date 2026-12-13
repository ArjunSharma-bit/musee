import javax.tools.*;
import com.sun.source.util.JavacTask;
import java.nio.file.*;
import java.util.*;
public class ParseSources {
 public static void main(String[] args)throws Exception{
  JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();DiagnosticCollector<JavaFileObject> ds=new DiagnosticCollector<>();
  try(StandardJavaFileManager fm=compiler.getStandardFileManager(ds,null,null);var paths=Files.walk(Path.of(args[0]))){
   var files=paths.filter(p->p.toString().endsWith(".java")).map(Path::toFile).toList();
   JavacTask t=(JavacTask)compiler.getTask(null,fm,ds,List.of("-proc:none","--release","17"),null,fm.getJavaFileObjectsFromFiles(files));
   for(var ignored:t.parse()){} boolean fail=false;for(var d:ds.getDiagnostics())if(d.getKind()==Diagnostic.Kind.ERROR){System.err.println(d);fail=true;}if(fail)System.exit(1);System.out.println("Java 17 syntax check passed for "+files.size()+" sources (no Android type checking).");
  }
 }
}
