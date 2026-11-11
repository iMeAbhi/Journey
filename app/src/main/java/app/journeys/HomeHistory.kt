package app.journeys

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import java.time.LocalDate

@Composable
internal fun HomeHistoryForm(initial:List<HomeBase>,today:LocalDate,close:()->Unit,save:(List<HomeBase>)->Unit){
    val homes=remember { mutableStateListOf<HomeBase>().apply { addAll(initial) } }
    var error by remember { mutableStateOf("") }
    Form("Home history",error,close,"Save",{
        if(homes.any{it.city.isBlank()||runCatching{LocalDate.parse(it.from)}.isFailure}||
            homes.map{it.from}.distinct().size!=homes.size){
            error="Enter a city and a different valid start date for each home."
        }else save(homes.map{it.copy(city=it.city.trim())}.sortedBy{it.from})
    }){
        homes.forEachIndexed{index,home->
            Field("Home city",home.city,{homes[index]=home.copy(city=it.take(120))})
            DateField("Home since",home.from){homes[index]=home.copy(from=it)}
            TextButton(onClick={homes.removeAt(index)}){Text("Remove home")}
        }
        TextButton(onClick={homes.add(HomeBase("",today.toString()))}){Text("Add home")}
    }
}
