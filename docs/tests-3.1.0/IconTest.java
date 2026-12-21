import com.dwinovo.numen.api.client.ui.svg.*;
import java.util.zip.*;
import java.util.*;
class IconTest {
 public static void main(String[] args)throws Exception{
  try(var z=new ZipFile(args[0])){
    int count=0;
    for(var f: Collections.list(z.entries()))if(f.getName().startsWith("assets/numen/icons/")&&f.getName().endsWith(".svg")){
      try(var stream=z.getInputStream(f)){
        var icon=SvgIcon.parse(stream);
        for(int size:new int[]{12,16,24})
            if(Arrays.stream(SvgRaster.rasterize(icon,size)).noneMatch(p->(p>>>24)>0))throw new Error(f.getName());
        count++;
      }
    }
    if(count!=67)throw new Error();
    System.out.println("Rendered "+count+" icons x 3 sizes OK");
  }
 }
}