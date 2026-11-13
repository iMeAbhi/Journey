package app.journeys

import dev.chrisbanes.haze.*
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable fun Modifier.quietClick(onClick:()->Unit)=clickable(interactionSource=remember{MutableInteractionSource()},indication=null,onClick=onClick)
val Teal=Color(0xFF126C64);val Coral=Color(0xFFD5775E)
val LocalStyle=staticCompositionLocalOf{"Solid"}
@Composable fun JourneysTheme(p:Prefs,content:@Composable ()->Unit){
 val dark=when(p.mode){"Dark"->true;"Light"->false;else->isSystemInDarkTheme()};val accent=when(p.accent){"Coral"->Color(0xFFAD503A);"Blue"->Color(0xFF326AA4);"Violet"->Color(0xFF7953A6);else->Teal}
 val ctx=LocalContext.current
 val colors=if(p.theme=="Material You"&&android.os.Build.VERSION.SDK_INT>=31){if(dark)dynamicDarkColorScheme(ctx)else dynamicLightColorScheme(ctx)}else if(dark)darkColorScheme(primary=lerp(accent,Color.White,.42f),onPrimary=Color(0xFF112724),background=Color(0xFF141C20),onBackground=Color(0xFFF3F2ED),surface=Color(0xFF202B30),onSurface=Color(0xFFF3F2ED),surfaceVariant=Color(0xFF2B393E),onSurfaceVariant=Color(0xFFBDC9C8),primaryContainer=lerp(Color(0xFF263236),accent,.30f),onPrimaryContainer=Color(0xFFE9F3EF),secondaryContainer=Color(0xFF2B393E),outline=Color(0xFF84918F))else lightColorScheme(primary=accent,onPrimary=Color.White,background=Color(0xFFFCFAF7),onBackground=Color(0xFF20282B),surface=Color.White,onSurface=Color(0xFF20282B),surfaceVariant=Color(0xFFF0F1ED),onSurfaceVariant=Color(0xFF626C6C),primaryContainer=lerp(Color.White,accent,.10f),onPrimaryContainer=Color(0xFF203734),secondaryContainer=Color(0xFFF1EEE8),outline=Color(0xFFA6AEAA))
 SideEffect{(ctx as? MainActivity)?.window?.let{WindowCompat.getInsetsController(it,it.decorView).apply{isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark}}}
 MaterialTheme(colorScheme=colors,shapes=Shapes(extraSmall=RoundedCornerShape(12.dp),small=RoundedCornerShape(16.dp),medium=RoundedCornerShape(20.dp),large=RoundedCornerShape(24.dp),extraLarge=RoundedCornerShape(28.dp))){CompositionLocalProvider(LocalContentColor provides colors.onBackground,LocalStyle provides p.theme,content=content)}
}
@Composable
fun Picture(ref: String?, modifier: Modifier = Modifier, description: String? = null) {
    val context = LocalContext.current
    val model = remember(context, ref) { photoModel(context, ref) }
    if (model != null) coil3.compose.AsyncImage(model, description, modifier, contentScale = ContentScale.Crop)
}

internal fun photoModel(context: android.content.Context, ref: String?): Any? = when {
    ref == null || !Photos.safe(ref) -> null
    ref in Photos.assets -> "file:///android_asset/${ref.substringAfter(':')}"
    else -> Photos.file(context, ref)
}

@Composable
fun Background(haze: HazeState? = null) {
    val background = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().then(if (haze != null) Modifier.hazeSource(haze) else Modifier).background(background)) {
        if (haze != null) {
            Picture("asset:coast.jpg", Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                background.copy(alpha = .78f), background.copy(alpha = .38f), background.copy(alpha = .72f)
            ))))
        }
    }
}

@Composable
fun GlassSurface(
    haze: HazeState?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(50)
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < .5f
    val effect = if (haze == null) {
        Modifier.background(surface)
    } else {
        Modifier.hazeEffect(haze, HazeStyle(
            backgroundColor = surface,
            tint = HazeTint(Color.White.copy(alpha = if (dark) .10f else .22f)),
            blurRadius = 28.dp
        ))
    }
    Box(modifier.shadow(9.dp, shape).clip(shape).then(effect).border(
        1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .65f), Color.White.copy(alpha = .14f))), shape
    ), content = content)
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val highContrast = android.provider.Settings.Secure.getInt(
        LocalContext.current.contentResolver, "high_text_contrast_enabled", 0
    ) != 0
    val style = LocalStyle.current
    val treatment = when {
        style == "Glass" && !highContrast -> {
            val dark = colors.surface.luminance() < .5f
            val top = colors.surface.copy(alpha = if (dark) .94f else .89f)
            val bottom = colors.surface.copy(alpha = if (dark) .82f else .74f)
            Modifier.shadow(6.dp, shape).clip(shape)
                .background(Brush.verticalGradient(listOf(top, bottom)))
                .border(1.dp, Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = if (dark) .34f else .96f),
                    Color.White.copy(alpha = .18f)
                )), shape)
        }
        style == "Material You" -> Modifier.background(colors.secondaryContainer, shape)
        else -> Modifier.background(colors.surface, shape)
    }
    Column(modifier.then(treatment), content = content)
}

fun modeIcon(mode:Mode):ImageVector=when(mode){Mode.FLIGHT->Icons.Outlined.Flight;Mode.TRAIN->Icons.Outlined.Train;Mode.ROAD->Icons.Outlined.DirectionsCar;Mode.BUS->Icons.Outlined.DirectionsBus;Mode.BIKE->Icons.Outlined.PedalBike;Mode.WALK->Icons.Outlined.DirectionsWalk;Mode.BOAT->Icons.Outlined.DirectionsBoat;else->Icons.Outlined.Route}
fun modeColor(mode:Mode)=when(mode){Mode.TRAIN->Teal;Mode.FLIGHT->Color(0xFF60A6CE);Mode.ROAD->Coral;Mode.BUS->Color(0xFFD4A64D);Mode.BIKE->Color(0xFF9983BA);else->Color(0xFF95B9A1)}
fun pretty(s:String,pattern:String="d MMM")=runCatching{LocalDate.parse(s).format(DateTimeFormatter.ofPattern(pattern,Locale.ENGLISH))}.getOrDefault(s)
fun nightLabel(count: Long) = "$count ${if (count == 1L) "night" else "nights"}"
fun dates(t:Trip)=if(t.start.isBlank())"Someday, somewhere" else "${pretty(t.start, if(t.start.take(4)==t.end.take(4)) "d MMM" else "d MMM yyyy")} – ${pretty(t.end,"d MMM yyyy")} · ${nightLabel(Travel.nights(t))}"
@Composable fun Avatar(p:Prefs,click:()->Unit,size:Int=36){Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).quietClick(onClick=click).testTag("avatar"),contentAlignment=Alignment.Center){if(p.avatar!=null)Picture(p.avatar,Modifier.fillMaxSize(),"Profile photo")else Text(p.name.split(' ').filter{it.isNotBlank()}.take(2).map{it.first().uppercaseChar()}.joinToString("").ifBlank{"ME"},fontSize=(size*.29f).sp,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold)}}
@Composable fun Heading(title:String,p:Prefs,subtitle:String?=null,add:(()->Unit)?=null,showAvatar:Boolean=true,profile:()->Unit){Row(Modifier.fillMaxWidth().padding(bottom=5.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(title,fontSize=27.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.7).sp);if(subtitle!=null)Text(subtitle,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=4.dp))};if(add!=null){IconButton(onClick=add,modifier=Modifier.size(38.dp).background(Coral.copy(alpha=.11f),CircleShape)){Icon(Icons.Outlined.Add,"Add trip",tint=Coral)};Spacer(Modifier.width(8.dp))};if(showAvatar)Avatar(p,profile)}}
@Composable fun Tabs(values:List<String>,selected:String,counts:Map<String,Int> = emptyMap(),select:(String)->Unit){Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.SpaceAround){values.forEach{label->Column(Modifier.quietClick{select(label)}.padding(horizontal=12.dp,vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(counts[label]?.let { "$label $it" } ?: label,fontSize=13.sp,fontWeight=if(label==selected)FontWeight.SemiBold else FontWeight.Normal,color=if(label==selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant);Spacer(Modifier.height(10.dp));Box(Modifier.height(2.dp).width(if(label==selected)55.dp else 0.dp).background(MaterialTheme.colorScheme.primary,CircleShape))}}}}
@Composable fun Divider(){HorizontalDivider(thickness=.6.dp,color=MaterialTheme.colorScheme.outline.copy(alpha=.22f))}
@Composable fun Section(title:String,action:String?=null,onAction:()->Unit={}){Row(Modifier.fillMaxWidth().padding(top=4.dp),verticalAlignment=Alignment.CenterVertically){Text(title,fontSize=16.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f));if(action!=null)TextButton(onClick=onAction){Text(action,fontSize=11.sp)}}}
@Composable fun Small(text:String,modifier:Modifier=Modifier){Text(text,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=modifier,lineHeight=18.sp)}
@Composable fun TripHero(t:Trip,today:LocalDate,click:()->Unit){Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer).quietClick(onClick=click).testTag("trip-${t.id}")){
 if(t.cover!=null){Picture(t.cover,Modifier.fillMaxSize());Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha=.05f),Color.Transparent,Color.Black.copy(alpha=.68f)))))}else Canvas(Modifier.fillMaxSize()){drawCircle(Teal.copy(alpha=.12f),size.width*.36f,androidx.compose.ui.geometry.Offset(size.width*.85f,size.height*.3f));drawCircle(Coral.copy(alpha=.10f),size.width*.28f,androidx.compose.ui.geometry.Offset(size.width*.75f,size.height*.7f))}
 val ink=if(t.cover!=null)Color.White else MaterialTheme.colorScheme.onBackground
 val day=Travel.daysUntil(t,today);val caption=if(t.kind==TripKind.PAST)"A chapter remembered"else if(day==null)"On your wishlist"else if(day>0)"In $day days"else if(t.end>=today.toString())"Happening now"else "Dates passed · review trip"
 Text(caption,fontSize=11.sp,color=ink,modifier=Modifier.align(Alignment.TopStart).padding(13.dp).clip(CircleShape).background(if(t.cover!=null)Color.Black.copy(alpha=.25f)else Color.White.copy(alpha=.45f)).padding(horizontal=12.dp,vertical=7.dp))
 Column(Modifier.align(Alignment.BottomStart).padding(17.dp)){Text(t.title,fontSize=24.sp,fontWeight=FontWeight.SemiBold,color=ink,maxLines=2);Text(dates(t),fontSize=12.sp,color=ink.copy(alpha=.92f),modifier=Modifier.padding(top=4.dp))}
 if(t.cover?.startsWith("asset:")==true)Text("Sample photo",fontSize=8.sp,color=Color.White,modifier=Modifier.align(Alignment.TopEnd).padding(13.dp))
}}
@Composable
fun TripRow(t: Trip, query: String = "", click: () -> Unit) {
 JourneyListRow(
  title = t.title,
  subtitle = if (t.start.isBlank()) "Wishlist" else dates(t),
  detail = if (query.isNotBlank() && !t.title.contains(query, true)) t.stops.firstOrNull { it.place.name.contains(query, true) }?.let { "Matched city: ${it.place.name}" }.orEmpty() else "",
  modes = t.legs.map { it.mode }.distinct(),
  cover = t.cover,
  icon = Icons.Outlined.Luggage,
  modifier = Modifier.testTag("trip-${t.id}"),
  click = click,
 )
}

@Composable
fun JourneyListRow(
 title: String,
 subtitle: String,
 cover: String?,
 icon: androidx.compose.ui.graphics.vector.ImageVector,
 modifier: Modifier = Modifier,
 detail: String = "",
 modes: List<Mode> = emptyList(),
 click: () -> Unit,
) {
 Row(modifier.fillMaxWidth().quietClick(onClick = click).padding(vertical = 11.dp),
  verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
  Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
   contentAlignment = Alignment.Center) {
   if (cover != null) Picture(cover, Modifier.fillMaxSize())
   else Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
  }
  Column(Modifier.weight(1f)) {
   Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
   if (subtitle.isNotBlank()) Small(subtitle)
   if (detail.isNotBlank()) Small(detail)
   if (modes.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { modes.forEach { mode -> Icon(modeIcon(mode), mode.label, Modifier.size(15.dp), tint = modeColor(mode)) } }
  }
  Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
 }
}
@Composable fun Stats(values:List<Pair<String,String>>, onTap:((String)->Unit)?=null){Row(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalArrangement=Arrangement.SpaceAround){values.forEach{(value,label)->Column(Modifier.then(if(onTap==null) Modifier else Modifier.clickable{onTap(label)}.padding(horizontal=10.dp,vertical=5.dp)),horizontalAlignment=Alignment.CenterHorizontally){Text(value,fontSize=24.sp,fontWeight=FontWeight.SemiBold);Small(label)}}}}
@Composable
fun MonthChart(values: List<Int>, onMonth: (Int) -> Unit = {}) {
 val peak = (values.maxOrNull() ?: 0).coerceAtLeast(1)
 val barColor = MaterialTheme.colorScheme.primary
 Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
  values.forEachIndexed { i, count ->
   Column(Modifier.weight(1f).clickable { onMonth(i + 1) }.testTag("trip-month-${i+1}"),
    horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.height(126.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
     if (count > 0) Box(Modifier.fillMaxWidth(.7f).height((110f * count / peak).dp)
      .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(barColor))
    }
    Text("JFMAMJJASOND"[i].toString(), fontSize = 9.sp, modifier = Modifier.padding(vertical = 7.dp))
   }
  }
 }
}
@Composable fun YearChart(counts:Map<Int,Int>,onYear:(Int)->Unit={}){
 if(counts.isEmpty()){Small("Your years of travel will appear here.");return}
 Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Bottom){
  val peak=counts.values.maxOrNull()!!.coerceAtLeast(1)
  for(year in counts.keys.min()..counts.keys.max()){val n=counts[year]?:0;Column(Modifier.width(42.dp).clickable{onYear(year)},horizontalAlignment=Alignment.CenterHorizontally){Small("$n");Box(Modifier.height(110.dp).fillMaxWidth(),contentAlignment=Alignment.BottomCenter){if(n>0)Box(Modifier.width(25.dp).height((100f*n/peak).dp).clip(RoundedCornerShape(topStart=6.dp,topEnd=6.dp)).background(MaterialTheme.colorScheme.primary))};Small("$year")}}
 }
}
@Composable fun ModeChart(counts:Map<Mode,Int>){val entries=counts.entries.sortedByDescending{it.value};val total=counts.values.sum();if(total==0){Small("Add transport legs to see how you travel.");return};val percentages=Travel.percentages(entries.map{it.value});Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)){Box(Modifier.size(122.dp),contentAlignment=Alignment.Center){Canvas(Modifier.fillMaxSize()){var angle=-90f;entries.forEach{(mode,count)->val sweep=count*360f/total;drawArc(modeColor(mode),angle,sweep,false,style=androidx.compose.ui.graphics.drawscope.Stroke(21.dp.toPx()),topLeft=androidx.compose.ui.geometry.Offset(12.dp.toPx(),12.dp.toPx()),size=androidx.compose.ui.geometry.Size(size.width-24.dp.toPx(),size.height-24.dp.toPx()));angle+=sweep}};Column(horizontalAlignment=Alignment.CenterHorizontally){Text("${entries.size}",fontSize=23.sp,fontWeight=FontWeight.Medium);Small("modes")}};Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){entries.forEachIndexed{i,(mode,_)->Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(8.dp).background(modeColor(mode),CircleShape));Text(mode.label,fontSize=12.sp,modifier=Modifier.weight(1f).padding(start=7.dp));Small("${percentages[i]}%")}}}}}
@Composable fun Empty(title:String,body:String,action:String?=null,click:()->Unit={}){Column(Modifier.fillMaxWidth().padding(vertical=22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Icon(Icons.Outlined.Explore,null,Modifier.size(30.dp),tint=MaterialTheme.colorScheme.primary);Text(title,fontSize=20.sp,fontWeight=FontWeight.SemiBold);Small(body);if(action!=null)Button(onClick=click){Text(action)}}}
