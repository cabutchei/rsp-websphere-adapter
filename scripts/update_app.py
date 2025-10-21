# Args: APP_NAME, APP_EAR
  import sys
  appName = sys.argv[0]
  earPath = sys.argv[1]
  print('Updating %s with %s' % (appName, earPath))
  AdminApp.update(appName, 'app', ['-operation', 'update', '-contents', earPath])
  AdminConfig.save()
  print('Updated %s' % appName)
