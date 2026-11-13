package app.journeys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.AtomicFile
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.*
import java.util.zip.*
import kotlin.math.roundToInt

object Photos {
 val assets=setOf("asset:kerala.jpg","asset:jaipur.jpg","asset:coast.jpg","asset:hills.jpg")
 private val filename=Regex("[a-f0-9-]{36}\\.jpg")
 fun safe(p:String?)=p==null||p in assets||filename.matches(p)
 fun refs(d:Data)=(listOfNotNull(d.prefs.avatar)+d.trips.flatMap{listOfNotNull(it.cover)+it.memories.flatMap{m->listOfNotNull(m.photo)+m.points.orEmpty().mapNotNull{p->p.venuePhoto}}}).distinct().filterNot{it.startsWith("asset:")}
 fun file(c:Context,p:String):File {require(filename.matches(p));return File(File(c.filesDir,"images").apply{mkdirs()},p)}
 fun read(c:Context,p:String?):Bitmap?=if(p==null||!safe(p))null else runCatching{if(p.startsWith("asset:"))c.assets.open(p.substringAfter(':')).use{BitmapFactory.decodeStream(it)}else BitmapFactory.decodeFile(file(c,p).path)}.getOrNull()
 fun import(c:Context,uri:Uri,avatar:Boolean=false):String {
  val src=ImageDecoder.createSource(c.contentResolver,uri)
  val bitmap=ImageDecoder.decodeBitmap(src){decoder,info,_->val scale=minOf(1f,1400f/maxOf(info.size.width,info.size.height));decoder.setTargetSize((info.size.width*scale).roundToInt().coerceAtLeast(1),(info.size.height*scale).roundToInt().coerceAtLeast(1));decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE}
  return save(c,bitmap,avatar)
 }
 fun save(c:Context,source:Bitmap,avatar:Boolean=false):String {val crop=if(avatar){val side=minOf(source.width,source.height);Bitmap.createBitmap(source,(source.width-side)/2,(source.height-side)/2,side,side)}else source;val scale=minOf(1f,(if(avatar)480f else 1400f)/maxOf(crop.width,crop.height));val image=Bitmap.createScaledBitmap(crop,(crop.width*scale).roundToInt().coerceAtLeast(1),(crop.height*scale).roundToInt().coerceAtLeast(1),true);val bytes=ByteArrayOutputStream().also{image.compress(Bitmap.CompressFormat.JPEG,82,it)}.toByteArray();require(bytes.size<=2_000_000){"Choose a smaller photo"};val name=uid()+".jpg";val af=AtomicFile(file(c,name));val stream=af.startWrite();try{stream.write(bytes);af.finishWrite(stream)}catch(e:Exception){af.failWrite(stream);throw e};return name}
 fun validImage(bytes:ByteArray):Boolean {val options=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,options);return options.outWidth in 1..1800&&options.outHeight in 1..1800}
}
class Store(private val c:Context){
 private companion object { val lock = Any() }
 private val file=AtomicFile(File(c.filesDir,"journeys.json"));private val gson=Gson()
 fun read():Data = synchronized(lock) {
  try {
   file.openRead().bufferedReader(Charsets.UTF_8).use { decode(it.readText()) }
  } catch (e: java.io.FileNotFoundException) {
   if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) throw e
   Data()
  }
 }
 fun encode(d:Data)=gson.toJson(d)
 fun decode(text:String):Data {require(text.length<=4_000_000){"History is too large"};val d=gson.fromJson(text,Data::class.java) ?: error("Empty history");Travel.validate(d);return d}
 fun save(d:Data): Unit = synchronized(lock) {Travel.validate(d);val bytes=encode(d).toByteArray(Charsets.UTF_8);require(bytes.size<=4_000_000);val stream=file.startWrite();try{stream.write(bytes);file.finishWrite(stream)}catch(e:Exception){file.failWrite(stream);throw e}}
 fun export(output:OutputStream){val d=read();ZipOutputStream(output.buffered()).use{zip->zip.putNextEntry(ZipEntry("data.json"));zip.write(encode(d).toByteArray());zip.closeEntry();Photos.refs(d).forEach{p->val photo=Photos.file(c,p);require(photo.exists()){ "A photo is missing" };zip.putNextEntry(ZipEntry("images/$p"));photo.inputStream().use{it.copyTo(zip)};zip.closeEntry()}}}
 fun restore(input:InputStream):Data {
  val entries=mutableMapOf<String,ByteArray>();var total=0
  ZipInputStream(input.buffered()).use{zip->var entry=zip.nextEntry;while(entry!=null){val name=entry.name;require(!entry.isDirectory&&(name=="data.json"||name.startsWith("images/")&&Photos.safe(name.substringAfter('/'))&&!name.substringAfter('/').startsWith("asset:"))){"Unexpected backup file"};require(!entries.containsKey(name)&&entries.size<5000);val out=ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val n=zip.read(buffer);if(n<0)break;total+=n;require(total<=100_000_000&&out.size()+n<=4_000_000){"Backup is too large"};out.write(buffer,0,n)};entries[name]=out.toByteArray();entry=zip.nextEntry}}
  val d=decode(entries["data.json"]?.toString(Charsets.UTF_8) ?: error("Missing history"));val refs=Photos.refs(d);refs.forEach{require(Photos.validImage(entries["images/$it"] ?: error("Missing photo"))){"Invalid photo"}}
  // All content is validated first. Remap photo IDs to avoid overwriting existing images if save fails.
  val mapping=refs.associateWith{uid()+".jpg"};val created=mutableListOf<File>()
  try{mapping.forEach{(old,new)->val f=Photos.file(c,new);f.writeBytes(entries["images/$old"]!!);created+=f}
   fun ref(p:String?)=mapping[p] ?: p
   val next=d.copy(prefs=d.prefs.copy(avatar=ref(d.prefs.avatar),syncConnected=false,lastSync=0),trips=d.trips.map{it.copy(cover=ref(it.cover),memories=it.memories.map{m->m.copy(photo=ref(m.photo),points=m.points?.map{p->p.copy(venuePhoto=ref(p.venuePhoto))})})});save(next);return next}catch(e:Exception){created.forEach{it.delete()};throw e}
 }
}
object Atlas {
 @Volatile private var cities:List<Place>?=null
 fun places(c:Context):List<Place> {cities?.let{return it};return synchronized(this){cities ?: c.assets.open("cities.json").bufferedReader().use{Gson().fromJson<List<Place>>(it,object:TypeToken<List<Place>>(){}.type)}.also{cities=it}}}
 fun search(c:Context,q:String):List<Place>{if(q.trim().length<2)return emptyList();val query=q.trim();return places(c).asSequence().filter{it.name.contains(query,true)||it.alias.contains(query,true)}.sortedWith(compareBy<Place>{!it.name.equals(query,true)}.thenBy{!it.name.startsWith(query,true)}.thenByDescending{it.population}).take(12).toList()}
 fun resolve(c:Context,name:String):Place?=search(c,name).firstOrNull{it.name.equals(name,true)||it.alias.equals(name,true)}
}
