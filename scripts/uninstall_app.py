# Args: APP_NAME
import sys
appName = sys.argv[0]
  print('Uninstalling %s' % appName)
  AdminApp.uninstall(appName)
  AdminConfig.save()
  print('Uninstalled %s' % appName)
