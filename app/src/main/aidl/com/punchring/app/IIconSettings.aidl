package com.punchring.app;
interface IIconSettings {
 String read(int user) = 0;
 String write(int user, String value) = 1;
 void destroy() = 16777114;
}
