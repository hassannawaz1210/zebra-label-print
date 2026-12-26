package app.zebralabelprint.mobile;

import android.bluetooth.*;
import android.os.Handler;
import java.io.*;
import java.util.*;

/** Short, read-only checks. A manual action takes priority over either result. */
final class StartupChecks {
 final Main app;
 final Handler main;
 volatile boolean cancelled;
 final Closeable[] connections=new Closeable[2];
 StartupChecks(Main activity){app=activity;main=activity.main;}
 void start(String ip,String mac){
  new Thread(()->check(true,ip),"Startup Wi-Fi").start();
  new Thread(()->check(false,mac),"Startup Bluetooth").start();
 }
 static void close(Closeable link){
  if(link!=null)try{link.close();}catch(IOException ignored){}
 }
 synchronized void track(int index,Closeable link)throws IOException{
  if(cancelled){close(link);throw new IOException();}
  connections[index]=link;
 }
 synchronized void cancel(){
  cancelled=true;
  for(Closeable link:connections)close(link);
 }
 void check(boolean wifi,String saved){
  String address="",power="",hint="Not connected";
  int i=wifi?0:1;
  try{
   if(cancelled)return;
   Printer printer;
   String target;
   if(wifi){
    WifiPrinter network=new WifiPrinter(app);
    if(network.local==null){hint="No Wi-Fi";return;}
    Set<String> found=network.discover(saved);
    if(cancelled)return;
    if(found.contains(saved))target=saved;
    else if(found.size()==1)target=found.iterator().next();
    else if(!found.isEmpty()){hint="Choose printer";return;}
    else if(!saved.isEmpty()&&Printer.isHost(network.local.getAddress(),network.local.getPrefixLength(),java.net.InetAddress.getByName(saved)))target=saved;
    else return;
    printer=network.connect(target);
   }else{
    if(!app.allowed()){hint="Tap to allow";return;}
    BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
    if(adapter==null||!adapter.isEnabled()){hint="Bluetooth off";return;}
    Set<String> paired=new HashSet<>(),zebras=new HashSet<>();
    for(BluetoothDevice device:adapter.getBondedDevices()){
     String name=device.getName(),mac=device.getAddress();
     paired.add(mac);
     if(name!=null&&name.toUpperCase(Locale.ROOT).matches(".*(ZQ610|ZEBRA|XXZ[A-Z0-9]{8,}).*"))zebras.add(mac);
    }
    if(paired.contains(saved))target=saved;
    else if(zebras.size()==1)target=zebras.iterator().next();
    else{hint=paired.isEmpty()?"Tap to pair":"Choose printer";return;}
    BluetoothSocket socket=app.bluetoothSocket(target);
    track(i,socket);
    Runnable timeout=()->close(socket);
    main.postDelayed(timeout,8000);
    try{socket.connect();printer=new Printer(socket,socket.getInputStream(),socket.getOutputStream());}
    finally{main.removeCallbacks(timeout);}
   }
   track(i,printer);
   Runnable timeout=()->close(printer);
   main.postDelayed(timeout,5000);
   try{
    printer.identify();
    address=target;
    power=printer.get("power.relative_state_of_charge");
   }finally{main.removeCallbacks(timeout);}
  }catch(Exception ignored){
   // An unavailable printer should not interrupt editing or open a dialog.
  }finally{
   close(connections[i]);
   String result=address,charge=power,detail=hint;
   main.post(()->{if(!cancelled&&!app.isDestroyed()&&!app.isFinishing())app.checked(wifi,result,charge,detail);});
  }
 }
}
