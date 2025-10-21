# Args: APP_NAME, APP_EAR
  import sys
  appName = sys.argv[0]
  earPath = sys.argv[1]
  print('Installing %s from %s' % (appName, earPath))
  AdminApp.install(earPath, [
    '-appname', appName,
    '-usedefaultbindings',
    '-distributeApp',
    '-nouseMetaDataFromBinary',
    '-validateinstall', 'true'
  ])
  AdminConfig.save()
  print('Installed %s' % appName)
