module.exports = function (api) {
  const testing = api.env('test');
  return {
    presets: ['babel-preset-expo'],
    // Historical screens log profile and request objects. Keep them out of device logs.
    plugins: testing ? [] : ['transform-remove-console'],
  };
};
