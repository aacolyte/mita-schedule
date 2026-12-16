import io

p = 'app/src/main/res/layout/fragment_daily_schedule.xml'
s = io.open(p, encoding='utf-8').read()
idx = s.find('tools:text=')
end = s.find('"', idx + len('tools:text="'))
line = '            tools:text="Wednesday, Dec 16 \u2022 3 active tasks" />'
s = s[:idx] + line + s[end + 1:]
io.open(p, 'w', encoding='utf-8').write(s)
s = io.open(p, encoding='utf-8').read()
i = s.find('tools:text=')
print(s[i:i + 70])
