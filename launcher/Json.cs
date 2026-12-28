using System;
using System.Collections.Generic;
using System.Globalization;
using System.Text;

namespace Aetherfall.Launcher
{
    /// <summary>
    /// Just enough JSON to change one entry of the official launcher's profile list and put everything else back
    /// exactly as it was: the order of the keys stays, and numbers keep their own spelling.
    /// </summary>
    static class Json
    {
        /// <summary>A number, true, false or null, as it was written.</summary>
        public sealed class Raw
        {
            public readonly string Text;
            public Raw(string text) { Text = text; }
        }

        public static object Parse(string text)
        {
            int at = 0;
            if (text.Length > 0 && text[0] == '\uFEFF') at = 1;
            object value = Value(text, ref at, 0);
            Skip(text, ref at);
            if (at != text.Length) throw new FormatException("Unexpected text after the end at " + at);
            return value;
        }

        static void Skip(string t, ref int at)
        {
            while (at < t.Length && (t[at] == ' ' || t[at] == '\t' || t[at] == '\r' || t[at] == '\n')) at++;
        }

        static char Next(string t, ref int at)
        {
            Skip(t, ref at);
            if (at >= t.Length) throw new FormatException("The file ends too early");
            return t[at];
        }

        static object Value(string t, ref int at, int depth)
        {
            if (depth > 64) throw new FormatException("Nested too deeply");
            char c = Next(t, ref at);
            if (c == '{')
            {
                var map = new Dictionary<string, object>();
                at++;
                if (Next(t, ref at) == '}') { at++; return map; }
                while (true)
                {
                    if (Next(t, ref at) != '"') throw new FormatException("A key is missing at " + at);
                    string key = Text(t, ref at);
                    if (Next(t, ref at) != ':') throw new FormatException("A colon is missing at " + at);
                    at++;
                    map[key] = Value(t, ref at, depth + 1);
                    c = Next(t, ref at);
                    at++;
                    if (c == '}') return map;
                    if (c != ',') throw new FormatException("A comma is missing at " + (at - 1));
                }
            }
            if (c == '[')
            {
                var list = new List<object>();
                at++;
                if (Next(t, ref at) == ']') { at++; return list; }
                while (true)
                {
                    list.Add(Value(t, ref at, depth + 1));
                    c = Next(t, ref at);
                    at++;
                    if (c == ']') return list;
                    if (c != ',') throw new FormatException("A comma is missing at " + (at - 1));
                }
            }
            if (c == '"') return Text(t, ref at);
            int from = at;
            while (at < t.Length && (char.IsLetterOrDigit(t[at]) || t[at] == '-' || t[at] == '+' || t[at] == '.')) at++;
            string raw = t.Substring(from, at - from);
            double number;
            if (raw != "true" && raw != "false" && raw != "null" && !double.TryParse(raw, NumberStyles.Float, CultureInfo.InvariantCulture, out number))
                throw new FormatException("Unknown value at " + from);
            return new Raw(raw);
        }

        static string Text(string t, ref int at)
        {
            var b = new StringBuilder();
            at++;
            while (true)
            {
                if (at >= t.Length) throw new FormatException("A text never ends");
                char c = t[at++];
                if (c == '"') return b.ToString();
                if (c != '\\') { b.Append(c); continue; }
                if (at >= t.Length) throw new FormatException("A text never ends");
                c = t[at++];
                switch (c)
                {
                    case 'b': b.Append('\b'); break;
                    case 'f': b.Append('\f'); break;
                    case 'n': b.Append('\n'); break;
                    case 'r': b.Append('\r'); break;
                    case 't': b.Append('\t'); break;
                    case 'u':
                        if (at + 4 > t.Length) throw new FormatException("A text never ends");
                        b.Append((char)int.Parse(t.Substring(at, 4), NumberStyles.AllowHexSpecifier, CultureInfo.InvariantCulture));
                        at += 4;
                        break;
                    case '"': case '\\': case '/': b.Append(c); break;
                    default: throw new FormatException("Unknown escape at " + (at - 1));
                }
            }
        }

        public static string Write(object value)
        {
            var b = new StringBuilder();
            Write(b, value, 0);
            return b.ToString();
        }

        static void Line(StringBuilder b, int depth)
        {
            b.Append('\n').Append(' ', depth * 2);
        }

        static void Write(StringBuilder b, object value, int depth)
        {
            var map = value as Dictionary<string, object>;
            var list = value as List<object>;
            var raw = value as Raw;
            if (map != null)
            {
                b.Append('{');
                bool first = true;
                foreach (var pair in map)
                {
                    if (!first) b.Append(',');
                    first = false;
                    Line(b, depth + 1);
                    Quote(b, pair.Key);
                    b.Append(" : ");
                    Write(b, pair.Value, depth + 1);
                }
                if (!first) Line(b, depth);
                b.Append('}');
            }
            else if (list != null)
            {
                b.Append('[');
                for (int i = 0; i < list.Count; i++)
                {
                    if (i > 0) b.Append(',');
                    Line(b, depth + 1);
                    Write(b, list[i], depth + 1);
                }
                if (list.Count > 0) Line(b, depth);
                b.Append(']');
            }
            else if (raw != null) b.Append(raw.Text);
            else if (value == null) b.Append("null");
            else Quote(b, value.ToString());
        }

        static void Quote(StringBuilder b, string text)
        {
            b.Append('"');
            foreach (char c in text)
            {
                if (c == '"' || c == '\\') b.Append('\\').Append(c);
                else if (c == '\n') b.Append("\\n");
                else if (c == '\r') b.Append("\\r");
                else if (c == '\t') b.Append("\\t");
                else if (c < 0x20 || char.IsSurrogate(c)) b.Append("\\u").Append(((int)c).ToString("x4", CultureInfo.InvariantCulture));
                else b.Append(c);
            }
            b.Append('"');
        }
    }
}
