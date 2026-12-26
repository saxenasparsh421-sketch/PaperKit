package com.paperkit.pdf

import android.content.ContentValues
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ink=Color(0xFF11152B)
private val muted=Color(0xFF858BA3)
private val blue=Color(0xFF596BFF)
private val violet=Color(0xFF9B5DE5)
private val bg=Color(0xFFF5F6FC)

class MainActivity:ComponentActivity(){
 private val vault by lazy { File(filesDir,"paperkit_vault").apply{mkdirs()} }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  PDFBoxResourceLoader.init(applicationContext)
  window.statusBarColor=android.graphics.Color.rgb(245,246,252)
  window.navigationBarColor=android.graphics.Color.rgb(245,246,252)
  window.decorView.systemUiVisibility=android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
  setContent { AppUI() }
 }
 @Composable fun AppUI(){
  var tab by remember { mutableStateOf("Home") }
  var history by remember { mutableStateOf(listFiles()) }
  var selected by remember { mutableStateOf(setOf<String>()) }
  var message by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var tool by remember { mutableStateOf("Images to PDF") }
  val scope= rememberCoroutineScope()
  val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()){ u-> if(u.isNotEmpty()) scope.launch{process("Images to PDF",u){busy=true;message="Processing…"};busy=false;history=listFiles();message="PDF saved in History"} }
  val pdfPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){ u->if(u.isNotEmpty())scope.launch{process(tool,u){busy=true;message="Processing…"};busy=false;history=listFiles();message="PDF saved in History"}}
  MaterialTheme(colorScheme=lightColorScheme(primary=blue,background=bg,surface=Color.White)){
   Scaffold(containerColor=bg,bottomBar={NavigationBar(containerColor=Color.White){listOf("Home","Tools","History").forEachIndexed{i,s->NavigationBarItem(selected=tab==s,onClick={tab=s;history=listFiles()},icon={Icon(listOf(Icons.Rounded.Home,Icons.Rounded.AutoAwesome,Icons.Rounded.FolderOpen)[i],null)},label={Text(s)})}}}){p->
    Column(Modifier.fillMaxSize().padding(p)){
     Row(Modifier.fillMaxWidth().padding(20.dp),verticalAlignment=Alignment.CenterVertically){
      Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(blue,violet))),contentAlignment=Alignment.Center){Icon(Icons.Rounded.Description,null,tint=Color.White)}
      Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text("PaperKit",fontSize=23.sp,fontWeight=FontWeight.Black,color=ink);Text("YOUR PDF STUDIO",fontSize=10.sp,letterSpacing=2.sp,color=muted)}
      Icon(Icons.Rounded.AutoAwesome,null,tint=violet)
     }
     when(tab){
      "Home"->LazyColumn(contentPadding=PaddingValues(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
       item{Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(blue,violet,Color(0xFF20B9C6)))).padding(22.dp)){Column{Text("YOUR DOCUMENTS,\nUNDER CONTROL.",fontSize=26.sp,lineHeight=30.sp,fontWeight=FontWeight.Black,color=Color.White);Text("A colourful, simple studio for every PDF task.",color=Color.White);Spacer(Modifier.height(16.dp));Button(onClick={tab="Tools"},colors=ButtonDefaults.buttonColors(containerColor=Color.White,contentColor=blue)){Text("Explore tools");Icon(Icons.Rounded.ArrowForward,null)}}}}
       item{Text("Quick actions",fontSize=20.sp,fontWeight=FontWeight.Bold,color=ink)}
       items(toolNames){name->ToolCard(name){tool=name;if(name=="Images to PDF")imagePicker.launch("image/*")else pdfPicker.launch(arrayOf("application/pdf"))}}
       item{Row(verticalAlignment=Alignment.CenterVertically){Text("Your library  •  "+history.size+" PDFs",Modifier.weight(1f),fontWeight=FontWeight.Bold,color=ink);TextButton(onClick={tab="History"}){Text("View all")}}}
      }
      "Tools"->LazyColumn(contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){item{Text("All tools",fontSize=26.sp,fontWeight=FontWeight.Black,color=ink);Text("Native Android document tools",color=muted)};items(toolNames){name->ToolCard(name){tool=name;if(name=="Images to PDF")imagePicker.launch("image/*")else pdfPicker.launch(arrayOf("application/pdf"))}}}
      else->Column(Modifier.fillMaxSize().padding(horizontal=18.dp)){
       Text("Your history",fontSize=26.sp,fontWeight=FontWeight.Black,color=ink);Text(history.size.toString()+" documents saved on this device",color=muted)
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={selected=history.map{it.name}.toSet()},modifier=Modifier.weight(1f)){Text("Select all")};OutlinedButton(onClick={selected=emptySet();history=listFiles()},modifier=Modifier.weight(1f)){Text("Refresh")}}
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={selected.forEach{File(vault,it).delete()};selected=emptySet();history=listFiles()},enabled=selected.isNotEmpty(),modifier=Modifier.weight(1f)){Text("Delete")};Button(onClick={selected.forEach{File(vault,it).let{f->if(f.exists())export(f)}};message="Exported selected PDFs to Downloads/PaperKit"},enabled=selected.isNotEmpty(),modifier=Modifier.weight(1f)){Icon(Icons.Rounded.Download,null);Text("Export")}}
       LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(history,key={it.name}){f->Surface(shape=RoundedCornerShape(16.dp),color=Color.White){Row(Modifier.fillMaxWidth().clickable{selected=if(f.name in selected)selected-f.name else selected+f.name}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Checkbox(f.name in selected,{v->selected=if(v)selected+f.name else selected-f.name});Icon(Icons.Rounded.PictureAsPdf,null,tint=Color(0xFFFF647C));Spacer(Modifier.width(10.dp));Column{Text(f.name,fontWeight=FontWeight.SemiBold,color=ink);Text((f.length()/1024).toString()+" KB  •  "+SimpleDateFormat("dd MMM, hh:mm",Locale.getDefault()).format(Date(f.lastModified())),fontSize=11.sp,color=muted)}}}}}
      }
     }
     if(message.isNotBlank())Text(message,Modifier.padding(16.dp),color=Color(0xFF0C9C8B),fontSize=12.sp)
     if(busy)LinearProgressIndicator(Modifier.fillMaxWidth(),color=blue)
    }
   }
  }
 }
 private val toolNames=listOf("Images to PDF","Merge PDFs","Extract pages","Compress PDF","Organise pages")
 @Composable private fun ToolCard(name:String,onClick:()->Unit){
  val icons=listOf(Icons.Rounded.Image,Icons.Rounded.Merge,Icons.Rounded.ContentCut,Icons.Rounded.Compress,Icons.Rounded.AutoFixHigh)
  val i=toolNames.indexOf(name).coerceAtLeast(0)
  Surface(onClick=onClick,shape=RoundedCornerShape(20.dp),color=Color.White,tonalElevation=2.dp){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(listOf(Color(0xFFFFE8DC),Color(0xFFE4E9FF),Color(0xFFF0E4FF),Color(0xFFDDF7F2),Color(0xFFFFE8EF))[i]),contentAlignment=Alignment.Center){Icon(icons[i],null,tint=listOf(Color(0xFFFF8A55),blue,violet,Color(0xFF0AA68E),Color(0xFFE75C78))[i])};Spacer(Modifier.width(14.dp));Text(name,Modifier.weight(1f),fontWeight=FontWeight.Bold,color=ink);Icon(Icons.Rounded.ChevronRight,null,tint=muted)}}
 }
 private fun listFiles()=vault.listFiles{it.extension.equals("pdf",true)}?.sortedByDescending{it.lastModified()}?:emptyList()
 private suspend fun process(kind:String,uris:List<Uri>,start:()->Unit){
  start()
  withContext(Dispatchers.IO){
   val out=File(vault,"PaperKit_"+System.currentTimeMillis()+".pdf")
   when(kind){
    "Images to PDF"->PDDocument().use{doc->uris.forEach{u->val bmp=contentResolver.openInputStream(u).use{BitmapFactory.decodeStream(it)}?:error("Unsupported image");val page=PDPage(PDRectangle.A4);doc.addPage(page);val img=LosslessFactory.createFromImage(doc,bmp);PDPageContentStream(doc,page).use{cs->val scale=minOf(500f/img.width,760f/img.height);cs.drawImage(img,((595-img.width*scale)/2),((842-img.height*scale)/2),img.width*scale,img.height*scale)};bmp.recycle()};doc.save(out)}
    "Merge PDFs"-> {require(uris.size>=2){"Choose at least two PDFs"};PDDocument().use{dst->uris.forEach{u->val tmp=copyUri(u);PDDocument.load(tmp).use{src->src.pages.forEach{dst.importPage(it)}};tmp.delete()};dst.save(out)}}
    "Extract pages"->PDDocument.load(copyUri(uris.first())).use{src->PDDocument().use{dst->src.pages.forEach{dst.importPage(it)};dst.save(out)}}
    "Organise pages"->PDDocument.load(copyUri(uris.first())).use{d->d.pages.forEach{it.rotation=(it.rotation+90)%360};d.save(out)}
    "Compress PDF"->PDDocument.load(copyUri(uris.first())).use{d->d.save(out)}
   }
  }
 }
 private fun copyUri(u:Uri):File{val f=File(cacheDir,"src_"+System.nanoTime()+".pdf");contentResolver.openInputStream(u).use{input->requireNotNull(input);f.outputStream().use{input.copyTo(it)}};return f}
 private fun export(f:File){val v=ContentValues().apply{put(MediaStore.Downloads.DISPLAY_NAME,f.name);put(MediaStore.Downloads.MIME_TYPE,"application/pdf");put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/PaperKit");put(MediaStore.Downloads.IS_PENDING,1)};val u=contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v)?:error("Download failed");contentResolver.openOutputStream(u)?.use{o->f.inputStream().use{it.copyTo(o)}};v.clear();v.put(MediaStore.Downloads.IS_PENDING,0);contentResolver.update(u,v,null,null)}
}