package com.punchring.app;
import java.io.*;
import java.util.concurrent.TimeUnit;
/** Privileged service: only the icon_blacklist setting, never arbitrary commands. */
public class IconSettingsService extends IIconSettings.Stub {
 private String run(String... args){try{Process p=new ProcessBuilder(args).redirectErrorStream(true).start();if(!p.waitFor(5,TimeUnit.SECONDS)){p.destroyForcibly();return "ERROR: timeout";}String s=new String(p.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).trim();return p.exitValue()==0?s:"ERROR: "+s;}catch(Exception e){return "ERROR: "+e.getClass().getSimpleName();}}
 public String read(int user){if(user<0||user>99999)return "ERROR: user";return run("settings","--user",String.valueOf(user),"get","secure","icon_blacklist");}
 public String write(int user,String value){if(user<0||user>99999||value==null||value.length()>2048||!value.matches("[A-Za-z0-9_,-]*"))return "ERROR: invalid value";String r=value.isEmpty()?run("settings","--user",String.valueOf(user),"delete","secure","icon_blacklist"):run("settings","--user",String.valueOf(user),"put","secure","icon_blacklist",value);return r.startsWith("ERROR:")?r:read(user);}
 public void destroy(){System.exit(0);}
}
