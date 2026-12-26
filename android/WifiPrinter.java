package app.zebralabelprint.mobile;

import android.content.Context;
import android.net.*;
import java.io.IOException;
import java.net.*;
import java.util.*;

final class WifiPrinter {
 final Network network;
 final LinkAddress local;

 WifiPrinter(Context context){
  ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
  Network selected=null;
  LinkAddress address=null;
  for(Network net:cm.getAllNetworks()){
   NetworkCapabilities caps=cm.getNetworkCapabilities(net);
   if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
     ||!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))continue;
   LinkProperties info=cm.getLinkProperties(net);
   if(info==null)continue;
   for(LinkAddress a:info.getLinkAddresses()){
    if(a.getAddress() instanceof Inet4Address&&a.getPrefixLength()>0&&a.getPrefixLength()<=30){
     selected=net;address=a;break;
    }
   }
   if(selected!=null)break;
  }
  network=selected;local=address;
 }

 Printer connect(String ip)throws IOException{
  Socket socket=network==null?new Socket():network.getSocketFactory().createSocket();
  return Printer.wifi(ip,socket);
 }

 private static final byte[] REQUEST={46,44,58,1,0,0};
 void query(DatagramSocket socket,InetAddress target){
  try{socket.send(new DatagramPacket(REQUEST,REQUEST.length,target,4201));}catch(IOException ignored){}
 }
 void replies(DatagramSocket socket,Set<String> found,long until)throws IOException{
  byte[] buf=new byte[4096];
  while(System.nanoTime()<until){
   DatagramPacket packet=new DatagramPacket(buf,buf.length);
   int timeout=(int)((until-System.nanoTime())/1000000L);
   socket.setSoTimeout(Math.max(1,timeout));
   try{socket.receive(packet);}catch(SocketTimeoutException done){return;}
   if(local!=null&&!Printer.isHost(local.getAddress(),local.getPrefixLength(),packet.getAddress()))continue;
   if(Printer.zebraReply(packet))found.add(packet.getAddress().getHostAddress());
  }
 }
 Set<String> discover(String saved)throws IOException{
  Set<String> found=new LinkedHashSet<>();
  try(DatagramSocket socket=new DatagramSocket(null)){
   if(network!=null)network.bindSocket(socket);
   socket.bind(new InetSocketAddress(local==null?null:local.getAddress(),0));
   socket.setBroadcast(true);
   if(local!=null){
    InetAddress self=local.getAddress();
    int prefix=local.getPrefixLength();
    List<InetAddress> targets=Printer.destinations(self,prefix,saved);
    long deadline=System.nanoTime()+7000000000L;
    for(int pass=0;pass<2&&System.nanoTime()<deadline;pass++){
     for(int i=0;i<targets.size()&&System.nanoTime()<deadline;){
      for(int n=0;n<8&&i<targets.size();n++)query(socket,targets.get(i++));
      replies(socket,found,System.nanoTime()+55000000L);
      if(!found.isEmpty())break;
     }
     replies(socket,found,Math.min(deadline,System.nanoTime()+(found.isEmpty()?950000000L:180000000L)));
     if(!found.isEmpty())return found;
    }
    int broadcast=Printer.ipv4(self)|(-1>>>prefix);
    query(socket,InetAddress.getByAddress(java.nio.ByteBuffer.allocate(4).putInt(broadcast).array()));
   }
   query(socket,InetAddress.getByName("255.255.255.255"));
   replies(socket,found,System.nanoTime()+1000000000L);
  }
  return found;
 }
}
