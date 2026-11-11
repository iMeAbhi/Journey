package app.journeys

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.onSizeChanged
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

object Projection {
 fun x(lon:Double)=(lon+180)/360
 fun y(lat:Double):Double {val phi=Math.toRadians(lat.coerceIn(-85.0,85.0));return (1-ln(tan(phi)+1/cos(phi))/Math.PI)/2}
}
@Composable fun TravelMap(trips:List<Trip>,modifier:Modifier=Modifier,select:(Place)->Unit={}){
 val c=LocalContext.current
 val land by produceState<List<List<List<Double>>>>(emptyList()){value=withContext(Dispatchers.IO){c.assets.open("land.json").bufferedReader().use{Gson().fromJson(it,object:TypeToken<List<List<List<Double>>>>(){}.type)}}}
 val places=remember(trips){trips.flatMap{it.stops}.filterNot{it.transit}.map{it.place}.distinctBy{Travel.placeKey(it)}}
 val routePlaces=remember(trips){Travel.routePlaces(trips)}
 val visitedKeys=remember(places){places.map{Travel.placeKey(it)}.toSet()}
 var zoom by remember(trips){mutableFloatStateOf(1f)};var pan by remember(trips){mutableStateOf(Offset.Zero)};var world by remember{mutableStateOf(false)}
 val dark=MaterialTheme.colorScheme.background.luminance()<.5f
 val sea=if(dark)Color(0xFF1D3A46)else Color(0xFFCBE5E7);val ground=if(dark)Color(0xFF3D504E)else Color(0xFFF1EFE4);val border=if(dark)Color(0xFF75847A)else Color(0xFFB8C5B7)
 val coords=routePlaces.map{Projection.x(it.lon) to Projection.y(it.lat)}
 var minX=coords.minOfOrNull{it.first} ?: .0;var maxX=coords.maxOfOrNull{it.first} ?: 1.0;var minY=coords.minOfOrNull{it.second} ?: .12;var maxY=coords.maxOfOrNull{it.second} ?: .85
 if(world||coords.isEmpty()){minX=0.0;maxX=1.0;minY=.08;maxY=.92}
 val cx=(minX+maxX)/2;val cy=(minY+maxY)/2;val spanX=maxOf(.075,(maxX-minX)*1.65);val spanY=maxOf(.075,(maxY-minY)*1.65)
 var mapSize by remember{mutableStateOf(androidx.compose.ui.unit.IntSize.Zero)}
 fun project(lon:Double,lat:Double):Offset{val scale=minOf(mapSize.width/spanX,mapSize.height/spanY)*zoom;return Offset((mapSize.width/2+(Projection.x(lon)-cx)*scale).toFloat()+pan.x,(mapSize.height/2+(Projection.y(lat)-cy)*scale).toFloat()+pan.y)}
 Box(modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(20.dp)).background(sea).testTag("travel-map")){
  Canvas(Modifier.fillMaxSize().onSizeChanged{mapSize=it}.pointerInput(trips,world){detectTransformGestures{_,delta,scale,_->zoom=(zoom*scale).coerceIn(.6f,18f);pan+=delta}}.pointerInput(routePlaces,zoom,pan,world){detectTapGestures{tap->routePlaces.minByOrNull{(project(it.lon,it.lat)-tap).getDistance()}?.takeIf{(project(it.lon,it.lat)-tap).getDistance()<30.dp.toPx()}?.let(select)}}){
   clipRect{
    land.forEach{poly->val path=Path();poly.forEachIndexed{i,p->val pt=project(p[0],p[1]);if(i==0)path.moveTo(pt.x,pt.y)else path.lineTo(pt.x,pt.y)};path.close();drawPath(path,ground);drawPath(path,border,style=Stroke(.6.dp.toPx()))}
    trips.forEach{t->t.legs.forEach{leg->val a=t.stops.find{it.id==leg.from}?.place;val b=t.stops.find{it.id==leg.to}?.place;if(a!=null&&b!=null&&abs(a.lon-b.lon)<180)drawLine(modeColor(leg.mode),project(a.lon,a.lat),project(b.lon,b.lat),2.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),4.dp.toPx())))}}
    val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=if(dark)android.graphics.Color.WHITE else android.graphics.Color.rgb(36,58,56);textSize=11.sp.toPx();typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL);setShadowLayer(2f,0f,0f,if(dark)android.graphics.Color.BLACK else android.graphics.Color.WHITE)}
    routePlaces.take(100).forEachIndexed{i,p->val pt=project(p.lon,p.lat);val visited=Travel.placeKey(p) in visitedKeys;drawCircle(Color.White,5.5.dp.toPx(),pt);if(visited)drawCircle(Teal,4.dp.toPx(),pt)else drawCircle(Teal,4.dp.toPx(),pt,style=Stroke(1.7.dp.toPx()));if(i<10)drawContext.canvas.nativeCanvas.drawText(p.name,pt.x+8.dp.toPx(),pt.y-5.dp.toPx(),paint)}
   }
  }
  Column(Modifier.align(Alignment.TopEnd).padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
   FilledTonalIconButton(onClick={zoom=(zoom*1.4f).coerceAtMost(18f)},modifier=Modifier.size(34.dp)){Icon(Icons.Outlined.Add,"Zoom in",Modifier.size(18.dp))}
   FilledTonalIconButton(onClick={zoom=(zoom/1.4f).coerceAtLeast(.6f)},modifier=Modifier.size(34.dp)){Icon(Icons.Outlined.Remove,"Zoom out",Modifier.size(18.dp))}
   FilledTonalIconButton(onClick={zoom=1f;pan=Offset.Zero;world=!world},modifier=Modifier.size(34.dp)){Icon(Icons.Outlined.Public,if(world)"Fit places"else"World view",Modifier.size(18.dp))}
  }
  Text("● Visit   ○ Origin / transit · Natural Earth",fontSize=8.sp,color=if(dark)Color.White else Color(0xFF344F50),modifier=Modifier.align(Alignment.BottomStart).padding(9.dp).background(sea.copy(alpha=.8f)).padding(3.dp))
  if(land.isEmpty())CircularProgressIndicator(Modifier.align(Alignment.Center).size(26.dp))
 }
}
